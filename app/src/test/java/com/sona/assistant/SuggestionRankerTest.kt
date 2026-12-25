package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionRankerTest {

    @Test
    fun morningChips() {
        val chips = SuggestionRanker.chips(hour = 7)
        assertTrue(chips.contains("Weather"))
    }

    @Test
    fun nightChips() {
        val chips = SuggestionRanker.chips(hour = 22)
        assertEquals("Good night", chips.first())
    }

    @Test
    fun drivingChips() {
        val chips = SuggestionRanker.chips(hour = 12, driving = true)
        assertTrue(chips.contains("Navigate"))
    }

    @Test
    fun rankKeepsThree() {
        val ranked = SuggestionRanker.rank(listOf("weather", "weather", "joke"), hour = 9)
        assertEquals(3, ranked.size)
    }
}
