package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4: SMS compose parsing. Sona only opens the compose screen. */
class SmsPlanTest {

    @Test
    fun sendSmsToContactWithText() {
        assertEquals(SmsIntent("Mum", "I'm late"), SmsPlan.parse("send sms to Mum I'm late"))
        assertEquals(
            SmsIntent("Ritam", "call me"),
            SmsPlan.parse("send a text to Ritam saying call me")
        )
        assertEquals(SmsIntent("Ritam", "hi there"), SmsPlan.parse("sms Ritam: hi there"))
        assertEquals(
            SmsIntent("my mother", "I reached"),
            SmsPlan.parse("send a text message to my mother I reached")
        )
    }

    @Test
    fun smsWithoutTextOpensComposeOnly() {
        assertEquals(SmsIntent("Mum", ""), SmsPlan.parse("send sms to Mum"))
        assertEquals(SmsIntent("Mum", ""), SmsPlan.parse("sms Mum"))
    }

    @Test
    fun otherMessagesAreNotSms() {
        assertFalse(SmsPlan.looksLikeSms("message Mum I am late"))
        assertFalse(SmsPlan.looksLikeSms("whatsapp Mum"))
        assertNull(SmsPlan.parse("message Mum I am late"))
        assertNull(SmsPlan.parse("send sms to"))
        assertTrue(SmsPlan.looksLikeSms("send text to Mum"))
        assertNull(SmsPlan.parse("send an sms"))
    }

    @Test
    fun toolCallUsesValidatedArguments() {
        val call = SmsPlan.callFor(SmsIntent("Mum", "I'm late"))
        assertEquals("send_sms", call.name)
        assertEquals("Mum", call.args["contact"])
        assertEquals("I'm late", call.args["message"])
        val plain = SmsPlan.callFor(SmsIntent("Mum", ""))
        assertFalse(plain.args.containsKey("message"))
    }
}
