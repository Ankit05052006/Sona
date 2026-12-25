package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** These run on the computer, with no phone and no Android. */
class MemoryWindowTest {

    @Test
    fun trimKeepsLast8() {
        val turns = (1..10).map { MemoryTurn(false, "Turn $it") }
        val trimmed = MemoryWindow.trim(turns)
        assertEquals(8, trimmed.size)
        assertEquals("Turn 3", trimmed.first().text)
        assertEquals("Turn 10", trimmed.last().text)
    }

    @Test
    fun trimShortListUnchanged() {
        val turns = listOf(MemoryTurn(false, "Hi"), MemoryTurn(true, "Hello"))
        assertEquals(turns, MemoryWindow.trim(turns))
    }

    @Test
    fun appendTrimsTo8() {
        val turns = (1..8).map { MemoryTurn(false, "T$it") }
        val result = MemoryWindow.append(turns, MemoryTurn(false, "New"))
        assertEquals(8, result.size)
        assertEquals("New", result.last().text)
    }

    @Test
    fun formatForModelAlternates() {
        val turns = listOf(
            MemoryTurn(false, "Hello"),
            MemoryTurn(true, "Hi there"),
            MemoryTurn(false, "How are you?")
        )
        val text = MemoryWindow.formatForModel(turns)
        assertEquals("User: Hello\nAssistant: Hi there\nUser: How are you?", text)
    }

    @Test
    fun historyTextEmptyWhenNoTurns() {
        assertEquals("", MemoryWindow.historyText(emptyList()))
    }

    @Test
    fun isFollowUpDetectsPronouns() {
        assertTrue(FollowUpResolver.isFollowUp("call him"))
        assertTrue(FollowUpResolver.isFollowUp("what about tomorrow"))
        assertTrue(FollowUpResolver.isFollowUp("make it 8 instead"))
        assertTrue(FollowUpResolver.isFollowUp("and the capital?"))
    }

    @Test
    fun lastPersonNameSkipsPronoun() {
        val turns = listOf(
            MemoryTurn(false, "call Ankit"),
            MemoryTurn(true, "Calling Ankit"),
            MemoryTurn(false, "call him")
        )
        assertEquals("Ankit", FollowUpResolver.lastPersonName(turns))
    }

    @Test
    fun lastPersonNameNullWhenNoCall() {
        val turns = listOf(MemoryTurn(false, "what time is it"))
        assertNull(FollowUpResolver.lastPersonName(turns))
    }

    @Test
    fun expandFollowUpReplacesPronoun() {
        val turns = listOf(MemoryTurn(false, "call Rina"))
        val expanded = FollowUpResolver.expandFollowUp("call him", turns)
        assertEquals("call Rina", expanded)
    }
}