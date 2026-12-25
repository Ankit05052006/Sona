package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 4: media key words and tool values. */
class MediaRulesTest {

    @Test
    fun pauseAndResumeWords() {
        assertEquals(MediaKey.PLAY_PAUSE, MediaRules.parse("pause music"))
        assertEquals(MediaKey.PLAY_PAUSE, MediaRules.parse("resume"))
        assertEquals(MediaKey.PLAY_PAUSE, MediaRules.parse("continue the music"))
    }

    @Test
    fun nextPreviousAndStopWords() {
        assertEquals(MediaKey.NEXT, MediaRules.parse("next song"))
        assertEquals(MediaKey.NEXT, MediaRules.parse("skip track"))
        assertEquals(MediaKey.PREVIOUS, MediaRules.parse("previous track"))
        assertEquals(MediaKey.STOP, MediaRules.parse("stop music"))
        assertEquals(MediaKey.STOP, MediaRules.parse("stop the song"))
    }

    @Test
    fun searchPhrasesAreNotMediaKeys() {
        assertNull(MediaRules.parse("play shape of you"))
        assertNull(MediaRules.parse("play song on Spotify"))
        assertNull(MediaRules.parse("stop"))
        assertNull(MediaRules.parse("open camera"))
    }

    @Test
    fun toolValuesRoundTrip() {
        MediaKey.values().forEach { key ->
            assertEquals(key, MediaRules.fromValue(MediaRules.value(key)))
        }
        assertEquals(MediaKey.PLAY_PAUSE, MediaRules.fromValue("PAUSE"))
        assertEquals(MediaKey.NEXT, MediaRules.fromValue("next-track"))
        assertNull(MediaRules.fromValue("loud"))
    }
}
