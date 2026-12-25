package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConverterTest {

    @Test
    fun kgToLb() {
        val r = Converter.convert("10 kg in lb")!!
        assertEquals(22.05, r.value, 0.01)
        assertEquals("kg", r.from)
        assertEquals("lb", r.to)
    }

    @Test
    fun celsiusToFahrenheit() {
        val r = Converter.convert("100 celsius in fahrenheit")!!
        assertEquals(212.0, r.value, 0.01)
    }

    @Test
    fun dollarsToRupees() {
        val r = Converter.convert("100 dollars in rupees")!!
        assertEquals(8300.0, r.value, 0.01)
    }

    @Test
    fun notAConversion() {
        assertNull(Converter.convert("hello there"))
        assertTrue(!Converter.isConversion("what time is it"))
    }
}
