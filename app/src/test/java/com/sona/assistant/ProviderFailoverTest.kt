package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderFailoverTest {

    @Test
    fun preferredFirstWhenUp() {
        ProviderFailover.clear()
        val order = ProviderFailover.order("gemini", listOf("gemini", "groq", "byteplus"))
        assertEquals("gemini", order.first())
    }

    @Test
    fun downProviderSkipped() {
        ProviderFailover.clear()
        ProviderFailover.markDown("gemini", 60_000, 1000)
        assertTrue(ProviderFailover.isDown("gemini", 2000))
        val order = ProviderFailover.order("gemini", listOf("gemini", "groq"), 2000)
        assertEquals("groq", order.first())
    }

    @Test
    fun failoverErrors() {
        assertTrue(ProviderFailover.isFailoverError("Error 429 too many"))
        assertTrue(ProviderFailover.isFailoverError("read timed out"))
        assertFalse(ProviderFailover.isFailoverError("Error 401 bad key"))
    }

    @Test
    fun modelErrors() {
        assertTrue(ProviderFailover.isModelError("Error 404. model not found"))
        assertTrue(ProviderFailover.isModelError("ModelNotOpen: model has not activated"))
        assertFalse(ProviderFailover.isModelError("Error 400. Invalid JSON payload. Unknown name 'thinking'"))
    }
}
