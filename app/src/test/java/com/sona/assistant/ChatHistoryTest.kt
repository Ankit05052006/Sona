package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** UX: chat history save and load format. */
class ChatHistoryTest {

    @Test
    fun roundTripKeepsOrderAndSender() {
        val lines = listOf(
            Line(true, "Sona is ready."),
            Line(false, "what time is it"),
            Line(true, "It is 5:00 PM.")
        )
        assertEquals(lines, ChatHistory.decode(ChatHistory.encode(lines)))
    }

    @Test
    fun newlinesAndTabsAreCleaned() {
        val lines = listOf(Line(false, "first line\nsecond\tline"))
        val raw = ChatHistory.encode(lines)
        assertEquals(1, raw.split("\n").size)
        val back = ChatHistory.decode(raw)
        assertEquals(Line(false, "first line second line"), back[0])
    }

    @Test
    fun badRowsAreSkipped() {
        val raw = "S\tok\nbroken row\nX\tunknown sender\nU\t\nS\tgood"
        val back = ChatHistory.decode(raw)
        assertEquals(listOf(Line(true, "ok"), Line(true, "good")), back)
    }

    @Test
    fun capsAtSixtyLines() {
        val lines = (1..80).map { Line(false, "line $it") }
        val raw = ChatHistory.encode(lines)
        assertFalse(raw.contains("line 20\n"))
        assertTrue(raw.contains("line 80"))
        val back = ChatHistory.decode(raw)
        assertEquals(ChatHistory.MAX_LINES, back.size)
        assertEquals("line 21", back.first().text)
        assertEquals("line 80", back.last().text)
    }

    @Test
    fun emptyInputGivesEmptyList() {
        assertEquals(emptyList<Line>(), ChatHistory.decode(null))
        assertEquals(emptyList<Line>(), ChatHistory.decode(""))
        assertEquals("", ChatHistory.encode(emptyList()))
    }
}
