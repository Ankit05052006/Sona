package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalTextTest {

    @Test
    fun everyLanguageHasLocalPhrases() {
        for (lang in Languages.all) {
            if (lang.code == "en-US") continue
            assertTrue("missing phrases for ${lang.code}", lang.code in LocalText.coveredLanguages)
            val p = LocalText.phrases(lang.code)
            assertTrue(p.answer.isNotBlank())
            assertTrue(p.divideByZero.isNotBlank())
            assertTrue(p.weatherFail.isNotBlank())
            assertTrue(p.clear.isNotBlank())
        }
    }

    @Test
    fun everyLanguageHasLocalJokes() {
        for (lang in Languages.all) {
            if (lang.code == "en-US") continue
            val jokes = LocalJokes.forLanguage(lang.code)
            assertNotNull("missing jokes for ${lang.code}", jokes)
            assertEquals(4, jokes!!.size)
            assertTrue(jokes.all { it.isNotBlank() })
        }
    }

    @Test
    fun mathsRepliesUseChosenLanguage() {
        assertEquals("उत्तर: 4", LocalText.answer("hi-IN", "4"))
        assertEquals("பதில்: 4", LocalText.answer("ta-IN", "4"))
        assertEquals("Answer: 4", LocalText.answer("xx-XX", "4"))
    }

    @Test
    fun weatherReplyUsesChosenLanguageAndEnglishFallback() {
        val hindi = LocalText.weather("hi-IN", "Delhi", 15, 0, 19, 9)
        assertTrue(hindi.contains("दिल्ली") || hindi.contains("Delhi"))
        assertTrue(hindi.contains("साफ़"))
        assertTrue(hindi.contains("15°C"))
        val english = LocalText.weather("en-US", "Delhi", 15, 0, 19, 9)
        assertTrue(english.startsWith("In Delhi it is 15 degrees Celsius and clear."))
        assertTrue(english.contains("high is 19"))
    }

    @Test
    fun everyWeatherCodeHasWordsInEveryLanguage() {
        for (lang in LocalText.coveredLanguages) {
            for (code in WeatherCode.knownCodes) {
                val word = LocalText.weatherCondition(lang, code)
                assertTrue("empty condition for $lang code $code", word.isNotBlank())
            }
        }
    }

    @Test
    fun everyLanguageChoiceIsCovered() {
        val all = Languages.all.map { it.code }.toSet()
        val covered = (LocalText.coveredLanguages + LocalJokes.coveredLanguages + "en-US").toSet()
        assertEquals(all, covered)
    }
}
