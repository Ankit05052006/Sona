package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FactsRestoreTest {

    @Test
    fun restoreFactsReplaceOldFacts() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.setFact(c, "brother", "Old Name")

        Prefs.replaceFacts(c, mapOf("sister" to "Mina", "brother" to "Ritam"))

        assertEquals("Mina", Prefs.fact(c, "sister"))
        assertEquals("Ritam", Prefs.fact(c, "brother"))
        assertNull(Prefs.fact(c, "mother"))
        val relations = Prefs.allFacts(c).keys.map { it.removePrefix("fact_") }.toSet()
        assertEquals(setOf("sister", "brother"), relations)
    }

    @Test
    fun restoreEmptyFactsRemovesAllOldFacts() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.setFact(c, "father", "Das")

        Prefs.replaceFacts(c, emptyMap())

        assertNull(Prefs.fact(c, "mother"))
        assertNull(Prefs.fact(c, "father"))
        assertTrue(Prefs.allFacts(c).isEmpty())
    }
}
