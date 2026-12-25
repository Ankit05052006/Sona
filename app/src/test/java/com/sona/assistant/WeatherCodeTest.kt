package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCodeTest {

    /** Every WMO weather code that Open-Meteo documents. */
    private val allWmoCodes = listOf(
        0, 1, 2, 3,
        45, 48,
        51, 53, 55, 56, 57,
        61, 63, 65, 66, 67,
        71, 73, 75, 77,
        80, 81, 82, 85, 86,
        95, 96, 99
    )

    @Test
    fun everyWmoCodeIsCovered() {
        assertEquals(allWmoCodes.sorted(), WeatherCode.knownCodes)
    }

    @Test
    fun everyWmoCodeHasItsOwnWords() {
        val seen = HashMap<String, Int>()
        for (code in allWmoCodes) {
            val words = WeatherCode.describe(code)
            assertTrue("empty words for $code", words.isNotBlank())
            assertNotEquals("code $code fell back to calm", "calm", words)
            val other = seen.put(words, code)
            assertEquals("codes $code and $other share the same words", null, other)
        }
    }

    @Test
    fun unknownCodeIsSafe() {
        assertEquals("calm", WeatherCode.describe(42))
        assertEquals("calm", WeatherCode.describe(-1))
    }
}
