package com.sona.assistant

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields

/** Pure helpers for the phone-only features: voice options, contact cards, and the privacy count. */

object VoiceOptions {
    const val SLOW = 0.85f
    const val NORMAL = 1.0f
    const val FAST = 1.15f
    const val NORMAL_PITCH = 0.92f
    const val VOLUME_MAX = 1f
    const val WHISPER_VOLUME = 0.4f
    private const val WHISPER_RATE_FACTOR = 0.85f
    private const val WHISPER_PITCH_FACTOR = 0.96f

    /** Cycles Slow -> Normal -> Fast -> Slow. */
    fun nextRate(current: Float): Float = when {
        current < 0.95f -> NORMAL
        current > 1.05f -> SLOW
        else -> FAST
    }

    fun label(rate: Float): String = when {
        rate < 0.95f -> "Slow"
        rate > 1.05f -> "Fast"
        else -> "Normal"
    }

    fun effectiveRate(rate: Float, whisper: Boolean): Float {
        val base = rate.coerceIn(0.6f, 1.5f)
        return if (whisper) base * WHISPER_RATE_FACTOR else base
    }

    fun effectivePitch(whisper: Boolean): Float =
        if (whisper) NORMAL_PITCH * WHISPER_PITCH_FACTOR else NORMAL_PITCH

    fun volume(whisper: Boolean): Float = if (whisper) WHISPER_VOLUME else VOLUME_MAX
}

/** One tappable contact choice: the label to show and the word to submit. */
data class ChoiceItem(val label: String, val command: String)

object ChoiceCard {
    private val WORDS = listOf("first", "second", "third", "fourth", "fifth")

    /** Builds up to 5 buttons. Same-name numbers show the last 4 digits. */
    fun items(options: List<ContactOption>, limit: Int = 5): List<ChoiceItem> {
        val counts = options.groupingBy { ContactMatch.norm(it.name) }.eachCount()
        return options.take(limit).mapIndexed { index, option ->
            val tail = option.number.filter { it.isDigit() }.takeLast(4)
            val sameName = (counts[ContactMatch.norm(option.name)] ?: 0) > 1
            val label = if (sameName && tail.length == 4) "${option.name} (ending $tail)" else option.name
            ChoiceItem(label, WORDS[index])
        }
    }
}

object PrivacyCount {
    /** ISO week id, for example "2026-W52". */
    fun weekId(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val fields = WeekFields.ISO
        val year = date.get(fields.weekBasedYear())
        val week = date.get(fields.weekOfWeekBasedYear())
        return "$year-W" + week.toString().padStart(2, '0')
    }

    /** Count after one more AI question. A new week starts again at 1. */
    fun bumped(storedWeek: String, storedCount: Int, nowWeek: String): Int =
        if (nowWeek == storedWeek) storedCount + 1 else 1

    /** Count to show for this week. 0 when the stored count is from an older week. */
    fun read(storedWeek: String, storedCount: Int, nowWeek: String): Int =
        if (nowWeek == storedWeek) storedCount else 0
}
