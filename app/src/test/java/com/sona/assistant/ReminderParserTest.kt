package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderParserTest {

    // Tuesday, 10 March 2026, 9:00 in the morning.
    private val now: LocalDateTime = LocalDateTime.of(2026, 3, 10, 9, 0)
    private val today: LocalDate = now.toLocalDate()

    @Test
    fun remindAt6pm() {
        val p = ReminderParser.parseAt("remind me at 6 pm to take medicine", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 10, 18, 0), p.at)
        assertEquals("Take medicine", p.message)
    }

    @Test
    fun remind730pm() {
        val p = ReminderParser.parseAt("remind me at 7:30 pm to call home", now) as ReminderResult.Ok
        assertEquals(19, p.at.hour)
        assertEquals(30, p.at.minute)
        assertEquals("Call home", p.message)
    }

    @Test
    fun at5WithoutSuffixAsksMorningOrEvening() {
        val p = ReminderParser.parseAt("remind me at 5 to call home", now) as ReminderResult.Ambiguous
        assertEquals(5, p.hour12)
        assertEquals(0, p.minute)
        assertEquals("Call home", p.message)
        assertEquals(false, ReminderParser.resolveAmbiguous("morning"))
        assertEquals(false, ReminderParser.resolveAmbiguous("am"))
        assertEquals(true, ReminderParser.resolveAmbiguous("evening"))
        assertEquals(true, ReminderParser.resolveAmbiguous("pm"))
        assertNull(ReminderParser.resolveAmbiguous("what is the weather"))
    }

    @Test
    fun eveningAt7() {
        val p = ReminderParser.parseAt("remind me at 7 to take medicine", now) as ReminderResult.Ambiguous
        assertEquals(7, p.hour12)
        val at = ReminderParser.atFor(p.date, p.hour12, p.minute, pm = true, now = now)
        assertEquals(LocalDateTime.of(2026, 3, 10, 19, 0), at)
    }

    @Test
    fun morningAt5AlreadyPassedMovesToTomorrow() {
        val p = ReminderParser.parseAt("remind me at 5 to pray", now) as ReminderResult.Ambiguous
        val at = ReminderParser.atFor(p.date, p.hour12, p.minute, pm = false, now = now)
        // 5 AM today already passed at 9 AM, so it moves to tomorrow.
        assertEquals(LocalDateTime.of(2026, 3, 11, 5, 0), at)
    }

    @Test
    fun in20Minutes() {
        val p = ReminderParser.parseAt("remind me in 20 minutes to drink water", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 10, 9, 20), p.at)
        assertEquals("Drink water", p.message)
    }

    @Test
    fun in2Hours() {
        val p = ReminderParser.parseAt("remind me in 2 hours to check the oven", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 10, 11, 0), p.at)
        assertEquals("Check the oven", p.message)
    }

    @Test
    fun in30Seconds() {
        val p = ReminderParser.parseAt("remind me in 30 seconds to test", now) as ReminderResult.Ok
        assertEquals(now.plusSeconds(30).withSecond(0).withNano(0), p.at)
    }

    @Test
    fun tomorrowAt8am() {
        val p = ReminderParser.parseAt("remind me tomorrow at 8 am to pay rent", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 11, 8, 0), p.at)
        assertEquals("Pay rent", p.message)
    }

    @Test
    fun todayAt9pm() {
        val p = ReminderParser.parseAt("remind me today at 9 pm to sleep", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 10, 21, 0), p.at)
    }

    @Test
    fun hour24Time() {
        val p = ReminderParser.parseAt("remind me at 14:30 to meet Ravi", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 10, 14, 30), p.at)
        assertEquals("Meet Ravi", p.message)
    }

    @Test
    fun passedTimeMovesToTomorrow() {
        val p = ReminderParser.parseAt("remind me at 8 am to stretch", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 11, 8, 0), p.at)
    }

    @Test
    fun noMessageUsesReminder() {
        val p = ReminderParser.parseAt("remind me at 6 pm", now) as ReminderResult.Ok
        assertEquals("Reminder", p.message)
    }

    @Test
    fun noTimeAsksWhen() {
        val p = ReminderParser.parseAt("remind me to call home", now) as ReminderResult.NeedTime
        assertEquals("Call home", p.message)
    }

    @Test
    fun notAReminder() {
        assertNull(ReminderParser.parseAt("what time is it", now))
        assertFalse(ReminderParser.isReminder("call home"))
    }

    @Test
    fun hindiWords() {
        // "kal subah 8 baje": tomorrow morning 8 o'clock.
        val p = ReminderParser.parseAt("remind me kal subah 8 baje to drink water", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 11, 8, 0), p.at)
        assertEquals("Drink water", p.message)
    }

    @Test
    fun bengaliAndMixedWords() {
        // Mixed Hindi/Bengali: "kal" = tomorrow, "সকাল" = morning, "টায়" = o'clock.
        val p = ReminderParser.parseAt("remind me kal সকাল 8 টায় to drink water", now) as ReminderResult.Ok
        assertEquals(LocalDateTime.of(2026, 3, 11, 8, 0), p.at)
        assertEquals("Drink water", p.message)
    }

    @Test
    fun replyReadsBackDayAndTime() {
        assertEquals(
            "Reminder set for 6:30 PM today: Call home.",
            ReminderParser.replyText(LocalDateTime.of(2026, 3, 10, 18, 30), "Call home", now)
        )
        assertEquals(
            "Reminder set for 8:00 AM tomorrow: Pay rent.",
            ReminderParser.replyText(LocalDateTime.of(2026, 3, 11, 8, 0), "Pay rent", now)
        )
        assertEquals(
            "Reminder set for 9:00 AM on 12 March: Submit form.",
            ReminderParser.replyText(LocalDateTime.of(2026, 3, 12, 9, 0), "Submit form", now)
        )
    }

    @Test
    fun notePrefix() {
        assertTrue(ReminderParser.isNote("note: buy milk"))
        assertEquals("buy milk", ReminderParser.noteText("note: buy milk"))
    }

    @Test
    fun expenseParse() {
        val raw = "spent 250 on lunch"
        assertTrue(ReminderParser.isExpense(raw))
        assertEquals(250.0, ReminderParser.expenseAmount(raw)!!, 0.001)
        assertEquals("Lunch", ReminderParser.expenseItem(raw))
    }
}
