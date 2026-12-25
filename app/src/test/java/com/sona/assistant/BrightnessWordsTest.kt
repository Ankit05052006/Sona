package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 4: brightness words and tool values. */
class BrightnessWordsTest {

    @Test
    fun upDownMaxAndPercent() {
        assertEquals(BrightnessCmd.Up, BrightnessWords.parse("brightness up"))
        assertEquals(BrightnessCmd.Up, BrightnessWords.parse("brighter"))
        assertEquals(BrightnessCmd.Down, BrightnessWords.parse("brightness down"))
        assertEquals(BrightnessCmd.Down, BrightnessWords.parse("dim screen"))
        assertEquals(BrightnessCmd.Max, BrightnessWords.parse("max brightness"))
        assertEquals(BrightnessCmd.Max, BrightnessWords.parse("full brightness"))
        assertEquals(BrightnessCmd.Set(60), BrightnessWords.parse("set brightness to 60%"))
        assertEquals(BrightnessCmd.Set(35), BrightnessWords.parse("brightness 35"))
    }

    @Test
    fun percentIsClamped() {
        assertEquals(BrightnessCmd.Set(100), BrightnessWords.parse("brightness 150"))
        assertEquals(BrightnessCmd.Set(0), BrightnessWords.parse("brightness 0"))
    }

    @Test
    fun otherPhrasesAreNotBrightness() {
        assertNull(BrightnessWords.parse("open settings"))
        assertNull(BrightnessWords.parse("volume up"))
        assertNull(BrightnessWords.parse("brightness"))
    }

    @Test
    fun toolValuesRoundTrip() {
        val cmds = listOf(BrightnessCmd.Up, BrightnessCmd.Down, BrightnessCmd.Max, BrightnessCmd.Set(40))
        cmds.forEach { cmd ->
            assertEquals(cmd, BrightnessWords.parseKey(BrightnessWords.key(cmd)))
        }
        assertEquals(BrightnessCmd.Set(80), BrightnessWords.parseKey("80"))
        assertNull(BrightnessWords.parseKey("sideways"))
    }
}
