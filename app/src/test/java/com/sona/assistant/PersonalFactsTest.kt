package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PersonalFactsTest {

    @Test
    fun rememberMother() {
        val f = PersonalFacts.parse("remember that my mother is Rina")!!
        assertEquals("mother", f.relation)
        assertEquals("Rina", f.name)
    }

    @Test
    fun relationInCall() {
        assertEquals("mom", PersonalFacts.relationIn("call my mom"))
    }

    @Test
    fun notAFact() {
        assertEquals(null, PersonalFacts.parse("what is the weather"))
    }
}
