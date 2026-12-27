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
        val file = listOf(
            File("src/main/assets/sona_kws/keywords.txt"),
            File("app/src/main/assets/sona_kws/keywords.txt")
        ).firstOrNull { it.exists() }
        assertTrue("keywords.txt is missing", file != null)
        val lines = file!!.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(lines, WakeKws.keywordLines)
        assertTrue(WakeKws.keywordLines.any { it.startsWith("▁SO N A") })
        assertTrue(WakeKws.keywordLines.any { it.startsWith("▁O K ▁SO N A") })
        assertTrue(WakeKws.keywordLines.any { it.startsWith("▁OKAY ▁SO N A") })
    }

        @Test
    fun strictKeywordLinesMatchTheAssetFile() {
        val file = listOf(
            File("src/main/assets/sona_kws/keywords_strict.txt"),
            File("app/src/main/assets/sona_kws/keywords_strict.txt")
        ).firstOrNull { it.exists() }
        assertTrue("keywords_strict.txt is missing", file != null)
        val lines = file!!.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(lines, WakeKws.strictKeywordLinesForTest())
    }

    @Test
    fun strictKeywordLinesContent() {
        val lines = WakeKws.strictKeywordLinesForTest()
        assertEquals(4, lines.size)
        assertTrue(lines.any { it.startsWith("▁HE Y ▁SO N A") })
        assertTrue(lines.any { it.startsWith("▁SO N A") })
        assertTrue(lines.any { it.startsWith("▁O K ▁SO N A") })
        assertTrue(lines.any { it.startsWith("▁OKAY ▁SO N A") })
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
        assertTrue(WakeKws.isWakeResult("OK SONA"))
        assertTrue(WakeKws.isWakeResult("OKAY SONA"))
        assertTrue(WakeKws.isWakeResult("▁HE Y ▁SO N A"))
        assertTrue(WakeKws.isWakeResult("▁O K ▁SO N A"))
        assertTrue(WakeKws.isWakeResult("▁OKAY ▁SO N A"))
        // The ":boost #threshold" part can come back with the keyword.
        assertTrue(WakeKws.isWakeResult("▁SO N A :2.0 #0.10"))
    }

    @Test
    fun quietSpeechGetsGainAndLoudSpeechDoesNot() {
        val quiet = ShortArray(1600) { 650 }
        val loud = ShortArray(1600) { 20000 }
        assertEquals(0f, WakeKws.rms(ShortArray(1600)), 0.0001f)
        val speech = WakeKws.nextGain(WakeKws.GainState(), WakeKws.rms(quiet))
        assertTrue(speech.gain > 1f)
        // A loud chunk drops the gain at once, so it cannot clip or distort.
        val loudAfter = WakeKws.nextGain(speech, WakeKws.rms(loud))
        assertEquals(1f, loudAfter.gain, 0.0001f)
        // Gain never goes above the cap.
        assertTrue(speech.gain <= WakeKws.MAX_GAIN)
    }

    @Test
    fun roomNoiseIsNotAmplified() {
        var state = WakeKws.GainState()
        val quietRoom = ShortArray(1600) { 100 }
        repeat(20) { state = WakeKws.nextGain(state, WakeKws.rms(quietRoom)) }
        assertEquals(1f, state.gain, 0.0001f)
        // A louder steady fan noise must settle back to gain 1 after the floor adapts.
        var fan = WakeKws.GainState()
        val fanNoise = ShortArray(1600) { 500 }
        repeat(200) { fan = WakeKws.nextGain(fan, WakeKws.rms(fanNoise)) }
        assertEquals(1f, fan.gain, 0.0001f)
    }

    @Test
    fun quietSpeechLiftsTowardTargetAndGapHoldsGain() {
        val quiet = ShortArray(1600) { 650 }
        val level = WakeKws.rms(quiet)
        var state = WakeKws.GainState()
        repeat(8) { state = WakeKws.nextGain(state, level) }
        assertTrue(state.gain > 2f)
        val out = FloatArray(1600)
        WakeKws.amplify(quiet, 1600, state.gain, out)
        val outRms = kotlin.math.sqrt(out.sumOf { (it * it).toDouble() } / 1600).toFloat()
        assertTrue(outRms > level * 2f)
        // A short gap between words holds the gain. A long silence drops it back to 1.
        var held = WakeKws.nextGain(state, 0f)
        assertTrue(held.gain > 1f)
        repeat(10) { held = WakeKws.nextGain(held, 0f) }
        assertEquals(1f, held.gain, 0.001f)
    }

    @Test
    fun effectiveGainScalesAdaptiveGainByBaseGain() {
        // effectiveGain = adaptive * BASE_GAIN, capped at MAX_GAIN * BASE_GAIN.
        assertEquals(2.5f, WakeKws.effectiveGain(1f), 0.0001f)
        assertEquals(5f, WakeKws.effectiveGain(2f), 0.0001f)
        assertEquals(WakeKws.MAX_GAIN * WakeKws.BASE_GAIN, WakeKws.effectiveGain(20f), 0.0001f)
        assertEquals(0f, WakeKws.effectiveGain(0f), 0.0001f)
    }

    @Test
    fun amplifiedSamplesDoNotClip() {
        val pcm = ShortArray(8) { 30000 }
        val out = FloatArray(8)
        WakeKws.amplify(pcm, 8, WakeKws.MAX_GAIN, out)
        assertTrue(out.all { it <= 1f && it >= -1f })
        assertTrue(out[0] > 30000f / 32768f)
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
