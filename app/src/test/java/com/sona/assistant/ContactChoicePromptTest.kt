package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactChoicePromptTest {

    @Test
    fun callPromptSaysOneOrTwoWithNoCancel() {
        val options = listOf(
            ContactOption("Ritam", "+919000000002"),
            ContactOption("Ritam Das", "+919000000003")
        )
        val text = contactChoicePromptText(options, PendingKind.CALL)
        assertTrue(text.contains("Say 1 or 2 to call"))
        assertFalse(text.contains("cancel", ignoreCase = true))
        assertFalse(text.contains("yes", ignoreCase = true))
    }

    @Test
    fun callPromptSingleOptionSaysOneToCall() {
        val options = listOf(ContactOption("Ritam", "+919000000002"))
        val text = contactChoicePromptText(options, PendingKind.CALL)
        assertTrue(text.contains("Say 1 to call"))
        assertFalse(text.contains("cancel", ignoreCase = true))
        assertFalse(text.contains("yes", ignoreCase = true))
    }

    @Test
    fun smsPromptKeepsCancel() {
        val options = listOf(
            ContactOption("Ritam", "+919000000002"),
            ContactOption("Ritam Das", "+919000000003")
        )
        val text = contactChoicePromptText(options, PendingKind.SMS)
        assertTrue(text.contains("first"))
        assertTrue(text.contains("second", ignoreCase = true))
        assertTrue(text.contains("cancel", ignoreCase = true))
    }

    @Test
    fun whatsappPromptKeepsCancel() {
        val options = listOf(
            ContactOption("Ritam", "+919000000002")
        )
        val text = contactChoicePromptText(options, PendingKind.WHATSAPP_CHAT)
        assertTrue(text.contains("or cancel", ignoreCase = true))
        assertFalse(text.contains("Say 1 to call"))
    }

    @Test
    fun pendingKindForActionMapsCorrectly() {
        assertEquals(PendingKind.CALL, pendingKindForAction("call"))
        assertEquals(PendingKind.SMS, pendingKindForAction("open the message"))
        assertEquals(PendingKind.WHATSAPP_CHAT, pendingKindForAction("open the chat"))
        assertEquals(PendingKind.WHATSAPP_CHAT, pendingKindForAction("delete"))
    }
}
