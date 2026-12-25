package com.sona.assistant

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One calendar entry. */
data class CalendarEvent(val title: String, val at: LocalDateTime, val durationMinutes: Int = 60)

/** What "what is on my calendar" asks for. [to] is not included. */
data class CalendarAsk(val from: LocalDateTime, val to: LocalDateTime, val label: String)

/**
 * Reads "add event dentist tomorrow at 5 pm" and "what is on my calendar tomorrow".
 * Pure Kotlin, so it has unit tests. A bare hour with no am or pm is refused,
 * so Sona asks for a clear time instead of guessing.
 */
object CalendarPlan {
    private val O = RegexOption.IGNORE_CASE

    /** One "add event" sentence. Null when the sentence is not a clear calendar add. */
    fun parseAdd(raw: String, now: LocalDateTime = LocalDateTime.now()): CalendarEvent? {
        val t = raw.lowercase(Locale.US).replace(Regex("\\s+"), " ").trim().trimEnd('.', '!', '?')
        val m = Regex(
            "^(?:add|create|schedule|set|new)\\s+(?:an?\\s+)?(?:to (?:my )?calendar[,\\s]*)?(.+)$"
        ).find(t) ?: return null
        val isCalendar = t.contains("calendar") ||
            t.startsWith("add event") || t.startsWith("new event") ||
            t.startsWith("create event") || t.startsWith("add meeting") ||
            t.startsWith("schedule ")
        if (!isCalendar) return null
        val body = m.groupValues[1]
            .replace(Regex("\\s+(?:to|on|in) (?:my )?calendar$"), "")
            .removePrefix("event ")
            .trim()
        if (body.isBlank()) return null
        val at = parseWhen(body, now) ?: return null
        val title = cleanTitle(body)
        return CalendarEvent(title, at)
    }

    /** Reads a time from words or from an ISO date-time string. Null when unclear. */
    fun parseWhen(text: String, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        val raw = text.trim()
        if (raw.isBlank()) return null
        try {
            return LocalDateTime.parse(raw)
        } catch (_: Exception) {
        }
        val t = raw.lowercase(Locale.US)
        val dayOffset = when {
            t.contains("day after tomorrow") -> 2
            t.contains("tomorrow") -> 1
            else -> 0
        }
        val cleaned = t
            .replace("day after tomorrow", " ")
            .replace("tomorrow", " ")
            .replace("today", " ")
            .replace("tonight", " ")
        val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)").find(cleaned)
            ?: Regex("(\\d{1,2}):(\\d{2})").find(cleaned)
            ?: return null
        var hour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        if (minute > 59) return null
        val suffix = m.groupValues.getOrNull(3).orEmpty().replace(".", "").trim()
        when (suffix) {
            "am" -> when {
                hour == 12 -> hour = 0
                hour in 1..11 -> {}
                else -> return null
            }
            "pm" -> when {
                hour == 12 -> {}
                hour in 1..11 -> hour += 12
                else -> return null
            }
            else -> if (hour !in 0..23) return null
        }
        var at = now.toLocalDate().plusDays(dayOffset.toLong()).atTime(hour, minute)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at
    }

    /** True for "what is on my calendar tomorrow", "any meetings today" and similar. */
    fun isQuery(raw: String, now: LocalDateTime = LocalDateTime.now()): Boolean =
        parseQuery(raw, now) != null

    fun parseQuery(raw: String, now: LocalDateTime = LocalDateTime.now()): CalendarAsk? {
        val t = raw.lowercase(Locale.US).trim()
        val looks = Regex("\\b(calendar|schedule|events?|meetings?|appointments?)\\b").containsMatchIn(t)
        if (!looks) return null
        if (parseAdd(raw, now) != null) return null
        val today = now.toLocalDate()
        return when {
            t.contains("tomorrow") -> CalendarAsk(
                today.plusDays(1).atStartOfDay(),
                today.plusDays(2).atStartOfDay(),
                "tomorrow"
            )
            t.contains("week") -> CalendarAsk(now, today.plusDays(7).atTime(23, 59), "this week")
            else -> CalendarAsk(now, today.plusDays(1).atStartOfDay(), "today")
        }
    }

    /** The range for a tool call with a simple day word. */
    fun askFor(day: String, now: LocalDateTime = LocalDateTime.now()): CalendarAsk {
        return when (day.trim().lowercase(Locale.US)) {
            "tomorrow" -> parseQuery("calendar tomorrow", now)!!
            "week", "this week" -> parseQuery("calendar this week", now)!!
            else -> parseQuery("calendar today", now)!!
        }
    }

    fun timeText(at: LocalDateTime): String =
        at.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

    /** "5:00 PM today" or "5:00 PM tomorrow". */
    fun describeWhen(at: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
        val day = when (at.toLocalDate()) {
            now.toLocalDate() -> "today"
            now.toLocalDate().plusDays(1) -> "tomorrow"
            else -> "on " + at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.US))
        }
        return "${timeText(at)} $day"
    }

    fun describe(event: CalendarEvent, now: LocalDateTime = LocalDateTime.now()): String =
        "${event.title} at ${describeWhen(event.at, now)}"

    fun formatList(events: List<CalendarEvent>, label: String, now: LocalDateTime = LocalDateTime.now()): String {
        if (events.isEmpty()) return "You have no events $label."
        val head = if (events.size == 1) "You have 1 event $label: "
        else "You have ${events.size} events $label: "
        return head + events.take(5).joinToString(". ") { describe(it, now) } + "."
    }

    private fun cleanTitle(body: String): String {
        var title = body
        title = title.replace(Regex("\\b(?:tomorrow|today|tonight|day after tomorrow)\\b"), " ")
        title = title.replace(
            Regex("\\b(?:at|by|on)\\s+\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)?"),
            " "
        )
        title = title.replace(Regex("\\b\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?)\\b"), " ")
        title = title.replace(Regex("\\b\\d{1,2}:\\d{2}\\b"), " ")
        title = title.replace(Regex("[\\s,;:-]+"), " ").trim()
        if (title.isBlank()) return "Event"
        val cap = title.replaceFirstChar { it.titlecase(Locale.US) }
        return cap.take(80)
    }
}
