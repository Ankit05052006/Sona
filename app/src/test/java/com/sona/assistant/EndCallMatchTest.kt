package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndCallMatchTest {

    @Test
    fun findsEndCallLabels() {
        assertTrue(EndCallMatch.isEndLabel("End call"))
        assertTrue(EndCallMatch.isEndLabel("End call button"))
        assertTrue(EndCallMatch.isEndLabel("Hang up"))
        assertTrue(EndCallMatch.isEndLabel("End"))
        assertTrue(EndCallMatch.isEndLabel("Decline"))
        assertTrue(EndCallMatch.isEndLabel("Reject call"))
    }

    @Test
    fun doesNotMatchOtherWords() {
        assertFalse(EndCallMatch.isEndLabel("Send message"))
        assertFalse(EndCallMatch.isEndLabel("Call ended."))
        assertFalse(EndCallMatch.isEndLabel("End-to-end encrypted"))
        assertFalse(EndCallMatch.isEndLabel("Leave a message"))
        assertFalse(EndCallMatch.isEndLabel("Keypad"))
        assertFalse(EndCallMatch.isEndLabel(""))
    }

    @Test
    fun findsEndCallViewIds() {
        assertTrue(EndCallMatch.isEndId("com.android.dialer:id/end_call_button"))
        assertTrue(EndCallMatch.isEndId("com.whatsapp:id/endCallButton"))
        assertTrue(EndCallMatch.isEndId("com.samsung.android.incallui:id/hang_up"))
        assertFalse(EndCallMatch.isEndId("com.whatsapp:id/send_button"))
        assertFalse(EndCallMatch.isEndId("chat_list"))
    }

    @Test
    fun bestIndexPrefersEndCallOverSend() {
        val labels = listOf("Send message", "End call", "Keypad")
        val ids = listOf("send_button", "end_call_button", "dialpad")
        assertEquals(1, EndCallMatch.bestIndex(labels, ids))
        assertNull(EndCallMatch.bestIndex(listOf("End-to-end encrypted"), listOf("chat_info")))
        assertEquals(1, EndCallMatch.bestIndex(listOf("Send message", "Hang up"), listOf("send", "x")))
        assertEquals(1, EndCallMatch.bestIndex(listOf("", ""), listOf("send_button", "end_call_button")))
        assertNull(EndCallMatch.bestIndex(listOf("Send message", "Mute"), listOf("send", "mute")))
    }

    @Test
    fun emergencyScreenIsNeverTapped() {
        assertTrue(EndCallMatch.isEmergency("Emergency call 112"))
        assertFalse(EndCallMatch.isEmergency("End call"))
    }
}
