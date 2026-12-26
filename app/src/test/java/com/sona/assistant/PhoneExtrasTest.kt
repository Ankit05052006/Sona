package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PhoneExtrasTest {

    @Test
    fun voiceRateCyclesThroughThreeSpeeds() {
        assertEquals(VoiceOptions.FAST, VoiceOptions.nextRate(VoiceOptions.NORMAL), 0.001f)
        assertEquals(VoiceOptions.SLOW, VoiceOptions.nextRate(VoiceOptions.FAST), 0.001f)
        assertEquals(VoiceOptions.NORMAL, VoiceOptions.nextRate(VoiceOptions.SLOW), 0.001f)
        assertEquals("Slow", VoiceOptions.label(VoiceOptions.SLOW))
        assertEquals("Normal", VoiceOptions.label(VoiceOptions.NORMAL))
        assertEquals("Fast", VoiceOptions.label(VoiceOptions.FAST))
        // Unknown stored values still fall back to a safe band.
        assertEquals(VoiceOptions.FAST, VoiceOptions.nextRate(1.0f), 0.001f)
        assertEquals(VoiceOptions.NORMAL, VoiceOptions.nextRate(0.0f), 0.001f)
    }

    @Test
    fun whisperIsSlowerSofterAndLower() {
        assertEquals(1.0f, VoiceOptions.effectiveRate(1.0f, false), 0.001f)
        assertEquals(0.85f, VoiceOptions.effectiveRate(1.0f, true), 0.001f)
        assertEquals(VoiceOptions.VOLUME_MAX, VoiceOptions.volume(false), 0.001f)
        assertEquals(VoiceOptions.WHISPER_VOLUME, VoiceOptions.volume(true), 0.001f)
        assertTrue(VoiceOptions.effectivePitch(true) < VoiceOptions.effectivePitch(false))
        // Bad stored speed is clamped, not applied raw.
        assertEquals(1.5f, VoiceOptions.effectiveRate(99f, false), 0.001f)
        assertEquals(0.6f, VoiceOptions.effectiveRate(0f, false), 0.001f)
    }

    @Test
    fun choiceCardLabelsSameNameWithLastFourDigits() {
        val options = listOf(
            ContactOption("Ritam Das", "+919000000001"),
            ContactOption("Ritam Das", "+919000000002"),
            ContactOption("Sara", "+919000000003")
        )
        val items = ChoiceCard.items(options)
        assertEquals(3, items.size)
        assertEquals("Ritam Das (ending 0001)", items[0].label)
        assertEquals("first", items[0].command)
        assertEquals("Ritam Das (ending 0002)", items[1].label)
        assertEquals("second", items[1].command)
        assertEquals("Sara", items[2].label)
        assertEquals("third", items[2].command)
    }

    @Test
    fun choiceCardShowsAtMostFiveButtons() {
        val options = (1..7).map { ContactOption("Person $it", "+91900000010$it") }
        val items = ChoiceCard.items(options)
        assertEquals(5, items.size)
        assertEquals("fourth", items[3].command)
        assertEquals("fifth", items[4].command)
    }

    @Test
    fun choiceCardSkipsTailWhenNumbersAreTooShort() {
        val options = listOf(
            ContactOption("Ritam", "12"),
            ContactOption("Ritam", "34")
        )
        val items = ChoiceCard.items(options)
        assertEquals(listOf("Ritam", "Ritam"), items.map { it.label })
    }

    @Test
    fun privacyWeekIdUsesIsoWeeks() {
        val utc = ZoneId.of("UTC")
        // 1 Jan 2026 is a Thursday, in ISO week 2026-W01.
        val jan1 = java.time.Instant.parse("2026-01-01T10:00:00Z").toEpochMilli()
        assertEquals("2026-W01", PrivacyCount.weekId(jan1, utc))
        // 4 Jan 2026 is Sunday, still week 1. 5 Jan is Monday, week 2.
        val jan4 = java.time.Instant.parse("2026-01-04T23:59:00Z").toEpochMilli()
        val jan5 = java.time.Instant.parse("2026-01-05T00:01:00Z").toEpochMilli()
        assertEquals("2026-W01", PrivacyCount.weekId(jan4, utc))
        assertEquals("2026-W02", PrivacyCount.weekId(jan5, utc))
        // 29 Dec 2025 belongs to ISO week 2026-W01.
        val dec29 = java.time.Instant.parse("2025-12-29T12:00:00Z").toEpochMilli()
        assertEquals("2026-W01", PrivacyCount.weekId(dec29, utc))
    }

    @Test
    fun privacyCountStartsAtOneAndResetsOnNewWeek() {
        assertEquals(1, PrivacyCount.bumped("2026-W01", 0, "2026-W02"))
        assertEquals(1, PrivacyCount.bumped("", 9, "2026-W02"))
        assertEquals(5, PrivacyCount.bumped("2026-W02", 4, "2026-W02"))
        assertEquals(0, PrivacyCount.read("2026-W01", 7, "2026-W02"))
        assertEquals(7, PrivacyCount.read("2026-W02", 7, "2026-W02"))
    }
}
