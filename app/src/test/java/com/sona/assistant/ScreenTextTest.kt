package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Phase 5: screen agent command parsing. */
class ScreenTextTest {

    @Test
    fun tapCommands() {
        assertEquals(ScreenCmd.Tap("Send"), ScreenText.parse("tap Send"))
        assertEquals(ScreenCmd.Tap("Next"), ScreenText.parse("click on the Next button"))
        assertEquals(ScreenCmd.Tap("Settings"), ScreenText.parse("press Settings"))
        assertEquals(ScreenCmd.Tap("Open"), ScreenText.parse("tap \"Open\""))
    }

    @Test
    fun scrollAndNavigation() {
        assertEquals(ScreenCmd.ScrollDown, ScreenText.parse("scroll down"))
        assertEquals(ScreenCmd.ScrollUp, ScreenText.parse("scroll up"))
        assertEquals(ScreenCmd.Back, ScreenText.parse("go back"))
        assertEquals(ScreenCmd.Home, ScreenText.parse("go home"))
        assertNull(ScreenText.parse("tap"))
        assertNull(ScreenText.parse("open camera"))
    }

    @Test
    fun confirmationAndDescription() {
        assertEquals("Tap Send. Say yes or cancel.", ScreenText.confirmQuestion(ScreenCmd.Tap("Send")))
        assertEquals("Scroll down. Say yes or cancel.", ScreenText.confirmQuestion(ScreenCmd.ScrollDown))
        assertEquals("Go back.", ScreenText.describe(ScreenCmd.Back))
    }
}
