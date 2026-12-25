package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 5: local action log for the screen agent stays on the phone. */
class ActionLogTest {

    @Test
    fun roundTripKeepsEntries() {
        val list = listOf(
            ActionLogEntry(1000L, "Tap Send. (WhatsApp)", true),
            ActionLogEntry(2000L, "Tap Pay now. (Paytm)", false)
        )
        assertEquals(list, ActionLog.decode(ActionLog.encode(list)))
    }

    @Test
    fun pipesAndNewlinesAreCleaned() {
        val encoded = ActionLog.encode(listOf(ActionLogEntry(5L, "Tap A|B\nC", true)))
        val back = ActionLog.decode(encoded)
        assertEquals(1, back.size)
        assertEquals("Tap A/B C", back[0].action)
        assertTrue(back[0].allowed)
        assertEquals(1, encoded.split("\n").size)
    }

    @Test
    fun appendKeepsOnlyTheNewestHundred() {
        var list = emptyList<ActionLogEntry>()
        for (i in 1..120) {
            list = ActionLog.append(list, ActionLogEntry(i.toLong(), "Tap $i", true))
        }
        assertEquals(ActionLog.MAX, list.size)
        assertEquals(21L, list.first().atMillis)
        assertEquals(120L, list.last().atMillis)
        assertEquals(ActionLog.MAX, ActionLog.decode(ActionLog.encode(list)).size)
    }

    @Test
    fun badRowsAreSkipped() {
        val raw = "100|1|Tap Send\nbad\nabc|1|Tap\n200|2|Tap\n300|0|Tap Cancel"
        val back = ActionLog.decode(raw)
        assertEquals(2, back.size)
        assertEquals("Tap Send", back[0].action)
        assertFalse(back[1].allowed)
        assertEquals("Tap Cancel", back[1].action)
        assertEquals(emptyList<ActionLogEntry>(), ActionLog.decode(""))
        assertEquals(emptyList<ActionLogEntry>(), ActionLog.decode(null))
    }
}
