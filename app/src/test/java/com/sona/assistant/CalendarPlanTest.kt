package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Phase 4: calendar read and write parsing. */
class CalendarPlanTest {

    private val now = LocalDateTime.of(2026, 12, 25, 10, 0)

    @Test
    fun addEventTomorrowWithAmPm() {
        val e = CalendarPlan.parseAdd("add event dentist tomorrow at 5 pm", now)
        assertNotNull(e)
        assertEquals("Dentist", e!!.title)
        assertEquals(LocalDateTime.of(2026, 12, 26, 17, 0), e.at)
    }

    @Test
    fun scheduleMeetingWithColonTime() {
        val e = CalendarPlan.parseAdd("schedule meeting with Ravi at 6:30 pm tomorrow", now)
        assertEquals("Meeting with ravi", e!!.title)
        assertEquals(LocalDateTime.of(2026, 12, 26, 18, 30), e.at)
    }

    @Test
    fun addEventTodayWhenTimeIsStillAhead() {
        val e = CalendarPlan.parseAdd("add event lunch at 1 pm", now)
        assertEquals("Lunch", e!!.title)
        assertEquals(LocalDateTime.of(2026, 12, 25, 13, 0), e.at)
    }

    @Test
    fun addEventUses24HourTime() {
        val e = CalendarPlan.parseAdd("add event standup at 18:00", now)
        assertEquals(LocalDateTime.of(2026, 12, 25, 18, 0), e!!.at)
    }

    @Test
    fun bareHourIsRefusedSoSonaAsks() {
        assertNull(CalendarPlan.parseAdd("add event call mom at 5", now))
        assertNull(CalendarPlan.parseWhen("tomorrow at 5", now))
    }

    @Test
    fun otherSentencesAreNotCalendarAdds() {
        assertNull(CalendarPlan.parseAdd("set an alarm for 6", now))
        assertNull(CalendarPlan.parseAdd("open camera", now))
        assertNull(CalendarPlan.parseAdd("remind me at 7 pm to call home", now))
    }

    @Test
    fun parseWhenReadsIsoAndMidnight() {
        assertEquals(
            LocalDateTime.of(2026, 12, 26, 17, 0),
            CalendarPlan.parseWhen("2026-12-26T17:00", now)
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 26, 0, 15),
            CalendarPlan.parseWhen("tomorrow at 12:15 am", now)
        )
    }

    @Test
    fun pastTimeTodayMovesToTomorrow() {
        val at = CalendarPlan.parseWhen("today at 9 am", now)
        assertEquals(LocalDateTime.of(2026, 12, 26, 9, 0), at)
    }

    @Test
    fun queryForTodayTomorrowAndWeek() {
        val today = CalendarPlan.parseQuery("any meetings today", now)!!
        assertEquals("today", today.label)
        assertEquals(now, today.from)
        assertEquals(LocalDateTime.of(2026, 12, 26, 0, 0), today.to)

        val tomorrow = CalendarPlan.parseQuery("what is on my calendar tomorrow", now)!!
        assertEquals("tomorrow", tomorrow.label)
        assertEquals(LocalDateTime.of(2026, 12, 26, 0, 0), tomorrow.from)
        assertEquals(LocalDateTime.of(2026, 12, 27, 0, 0), tomorrow.to)

        val week = CalendarPlan.parseQuery("what is on my schedule this week", now)!!
        assertEquals("this week", week.label)
    }

    @Test
    fun addSentenceIsNotAQuery() {
        assertNull(CalendarPlan.parseQuery("add event dentist tomorrow at 5 pm", now))
        assertFalse(CalendarPlan.isQuery("add event dentist tomorrow at 5 pm", now))
        assertNull(CalendarPlan.parseQuery("open camera", now))
    }

    @Test
    fun askForToolDayWords() {
        assertEquals("tomorrow", CalendarPlan.askFor("tomorrow", now).label)
        assertEquals("today", CalendarPlan.askFor("", now).label)
        assertEquals("this week", CalendarPlan.askFor("week", now).label)
    }

    @Test
    fun listAndDescribeWithDayNames() {
        val today = CalendarEvent("Lunch", LocalDateTime.of(2026, 12, 25, 13, 0))
        val tomorrow = CalendarEvent("Dentist", LocalDateTime.of(2026, 12, 26, 17, 0))
        assertEquals("You have no events today.", CalendarPlan.formatList(emptyList(), "today", now))
        assertEquals(
            "You have 1 event today: Lunch at 1:00 PM today.",
            CalendarPlan.formatList(listOf(today), "today", now)
        )
        assertEquals(
            "You have 2 events today: Lunch at 1:00 PM today. Dentist at 5:00 PM tomorrow.",
            CalendarPlan.formatList(listOf(today, tomorrow), "today", now)
        )
        assertTrue(CalendarPlan.describeWhen(LocalDateTime.of(2026, 12, 27, 9, 0), now)
            .startsWith("9:00 AM on 27 December"))
    }
}
