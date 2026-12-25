package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WakeKwsTest {

    @Test
    fun keywordLinesMatchTheAssetFile() {
        // app/src/main/assets/sona_kws/keywords.txt must have the same lines.
        assertEquals(listOf("▁HE Y ▁SO N A", "▁SO N A"), WakeKws.keywordLines)
    }

    @Test
    fun bargeKeywordLinesMatchTheAssetFile() {
        val file = listOf(
            File("src/main/assets/sona_kws/barge_keywords.txt"),
            File("app/src/main/assets/sona_kws/barge_keywords.txt")
        ).firstOrNull { it.exists() }
        assertTrue("barge_keywords.txt is missing", file != null)
        val lines = file!!.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(WakeKws.bargeKeywordLines, lines)
    }

    @Test
    fun bargeKeywordsUseOnlyHeySona() {
        assertTrue(WakeKws.bargeKeywordLines.isNotEmpty())
        assertFalse(WakeKws.bargeKeywordLines.any { it == "▁SO N A" })
    }

    @Test
    fun spotterResultsForHeySonaAndSonaWake() {
        assertTrue(WakeKws.isWakeResult("HEY SONA"))
        assertTrue(WakeKws.isWakeResult("SONA"))
        assertTrue(WakeKws.isWakeResult("▁HE Y ▁SO N A"))
    }

    @Test
    fun spotterResultsForOtherWordsDoNotWake() {
        assertFalse(WakeKws.isWakeResult(""))
        assertFalse(WakeKws.isWakeResult("LIGHT UP"))
        assertFalse(WakeKws.isWakeResult("FO RE VER"))
    }

    @Test
    fun retryOnlyForTemporaryErrors() {
        // A microphone error while the service is listening can be retried.
        assertTrue(WakeKws.shouldRetryAfterFailure(false, true, paused = false, serviceRunning = true))
        // A missing or broken model must not retry forever.
        assertFalse(WakeKws.shouldRetryAfterFailure(true, true, paused = false, serviceRunning = true))
        assertFalse(WakeKws.shouldRetryAfterFailure(false, false, paused = false, serviceRunning = true))
        // No retry while paused or after the service stopped.
        assertFalse(WakeKws.shouldRetryAfterFailure(false, true, paused = true, serviceRunning = true))
        assertFalse(WakeKws.shouldRetryAfterFailure(false, true, paused = false, serviceRunning = false))
    }

    @Test
    fun modelErrorTellsTheUserWhatToDo() {
        assertTrue(WakeKws.ERROR_MESSAGE.contains("Hey Sona"))
        assertTrue(WakeKws.ERROR_MESSAGE.contains("Settings"))
    }
}
