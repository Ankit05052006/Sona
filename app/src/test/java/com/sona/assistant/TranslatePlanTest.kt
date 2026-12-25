package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4: translation command parsing. */
class TranslatePlanTest {

    @Test
    fun translateSentence() {
        val ask = TranslatePlan.parse("translate good morning to Hindi")
        assertNotNull(ask)
        assertEquals("good morning", ask!!.text)
        assertEquals("Hindi", ask.language)
        assertEquals("hi-IN", ask.code)
    }

    @Test
    fun howDoYouSaySentence() {
        val ask = TranslatePlan.parse("how do you say thank you in Bengali")
        assertEquals("thank you", ask!!.text)
        assertEquals("bn-IN", ask.code)
    }

    @Test
    fun quotesAreRemovedFromText() {
        val ask = TranslatePlan.parse("translate \"good night\" into Tamil")
        assertEquals("good night", ask!!.text)
        assertEquals("ta-IN", ask.code)
    }

    @Test
    fun unknownLanguageOrOtherSentenceGivesNull() {
        assertNull(TranslatePlan.parse("translate hello to Klingon"))
        assertNull(TranslatePlan.parse("hello"))
        assertNull(TranslatePlan.parse("open camera"))
        assertNull(TranslatePlan.parse("translate to Hindi"))
    }

    @Test
    fun askForAcceptsNameOrCode() {
        assertEquals("hi-IN", TranslatePlan.askFor("Good morning", "hindi")!!.code)
        assertEquals("hi-IN", TranslatePlan.askFor("Good morning", "hi-IN")!!.code)
        assertEquals("hi-IN", TranslatePlan.askFor("Good morning", "hi")!!.code)
        assertNull(TranslatePlan.askFor("", "hindi"))
        assertNull(TranslatePlan.askFor("hello", "xx"))
    }

    @Test
    fun promptNamesTheLanguageAndText() {
        val ask = TranslatePlan.parse("translate good morning to Hindi")!!
        val prompt = TranslatePlan.prompt(ask)
        assertTrue(prompt.contains("Hindi"))
        assertTrue(prompt.contains("good morning"))
        assertTrue(TranslatePlan.system().contains("only the translation"))
    }
}
