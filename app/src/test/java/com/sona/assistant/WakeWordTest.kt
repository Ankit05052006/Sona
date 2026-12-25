package com.sona.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordTest {

    @Test
    fun hearsHeySona() {
        assertTrue(WakeWord.isWake("hey Sona"))
        assertTrue(WakeWord.isWake("Hey, Sona!"))
        assertTrue(WakeWord.isWake("okay sona"))
    }

    @Test
    fun hearsSonaAlone() {
        assertTrue(WakeWord.isWake("Sona"))
        assertTrue(WakeWord.isWake("sona what time is it"))
    }

    @Test
    fun ignoresOtherWords() {
        assertFalse(WakeWord.isWake(""))
        assertFalse(WakeWord.isWake("sonal"))
        assertFalse(WakeWord.isWake("pritham"))
        assertFalse(WakeWord.isWake("what time is it"))
    }
}
