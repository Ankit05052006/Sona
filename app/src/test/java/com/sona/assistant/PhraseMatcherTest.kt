package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** These run on the computer, with no phone and no Android. */
class PhraseMatcherTest {

    private fun kind(sentence: String) = PhraseMatcher.match(sentence)?.kind
    private fun arg(sentence: String) = PhraseMatcher.match(sentence)?.arg

    // --- call blocking: these broke in the phone test ---

    @Test
    fun blockWithNumber() {
        assertEquals(CommandKind.BLOCK, kind("block 9876"))
        assertEquals("9876", arg("block 9876"))
    }

    @Test
    fun blockWithLongNumber() {
        assertEquals(CommandKind.BLOCK, kind("block +91 98765 43210"))
        assertEquals("+91 98765 43210", arg("block +91 98765 43210"))
    }

    @Test
    fun blockListIsNotBlock() {
        assertEquals(CommandKind.BLOCK_LIST, kind("blocked numbers"))
        assertEquals(CommandKind.BLOCK_LIST, kind("block list"))
    }

    @Test
    fun callLogCommandsAreGone() {
        // READ_CALL_LOG is removed, so these sentences now go to the AI model.
        assertNull(PhraseMatcher.match("who called last"))
        assertNull(PhraseMatcher.match("last call"))
        assertNull(PhraseMatcher.match("missed call"))
        // "block the last caller" no longer reads the call log: it asks for a number.
        assertEquals(CommandKind.BLOCK, kind("block the last caller"))
        assertEquals("", arg("block the last caller"))
    }

    @Test
    fun blockUnknownCallers() {
        assertEquals(CommandKind.BLOCK_UNKNOWN, kind("block unknown callers"))
    }

    @Test
    fun blockWithoutNumber() {
        assertEquals(CommandKind.BLOCK, kind("block"))
        assertEquals("", arg("block"))
    }

    @Test
    fun unblockAll() {
        assertEquals(CommandKind.UNBLOCK_ALL, kind("unblock all"))
        assertEquals(CommandKind.UNBLOCK_ALL, kind("unblock everything"))
    }

    @Test
    fun unblockOne() {
        assertEquals(CommandKind.UNBLOCK, kind("unblock 9876"))
        assertEquals("9876", arg("unblock 9876"))
    }

    // --- routines ---

    @Test
    fun goodNightIsARoutine() {
        val command = PhraseMatcher.match("good night")
        assertEquals(CommandKind.ROUTINE, command?.kind)
        assertEquals("Good night", command?.arg)
        assertEquals(4, Routines.byName("Good night")?.commands?.size)
    }

    @Test
    fun goodMorningIsARoutine() {
        assertEquals("Good morning", arg("good morning"))
    }

    @Test
    fun drivingModeIsARoutine() {
        assertEquals("Driving", arg("i am driving"))
    }

    // --- everyday commands ---

    @Test
    fun fillerWordsAreIgnored() {
        assertEquals(CommandKind.CAMERA, kind("hey sona please open the camera"))
        assertEquals(CommandKind.CAMERA, kind("Sona, could you open the camera?"))
    }

    @Test
    fun cameraAndPhoto() {
        assertEquals(CommandKind.CAMERA, kind("take a photo"))
        assertEquals(CommandKind.CAMERA, kind("open camera"))
    }

    @Test
    fun locationCommands() {
        assertEquals(CommandKind.LOCATION, kind("where am i"))
        assertEquals(CommandKind.LOCATION, kind("my location"))
        assertEquals(CommandKind.LOCATION, kind("current location"))
        assertEquals(CommandKind.LOCATION, kind("location"))
    }

    @Test
    fun callSomeone() {
        assertEquals(CommandKind.CALL, kind("call Ankit"))
        assertEquals("ankit", arg("call Ankit"))
    }

    @Test
    fun endCall() {
        assertEquals(CommandKind.END_CALL, kind("reject the call"))
        assertEquals(CommandKind.END_CALL, kind("hang up"))
    }

    @Test
    fun alarmNeedsATime() {
        assertEquals(CommandKind.ALARM, kind("set an alarm"))
        assertEquals("", arg("set an alarm"))
        assertEquals("7:30", arg("set an alarm for 7:30"))
        assertEquals("19:30", arg("set an alarm for 7:30 pm"))
        assertEquals("0:15", arg("alarm for 12:15 am"))
    }

    @Test
    fun timerMinutes() {
        assertEquals(CommandKind.TIMER, kind("timer 5 minutes"))
        assertEquals("300", arg("timer 5 minutes"))
    }

    @Test
    fun flashlight() {
        assertEquals(CommandKind.TORCH_ON, kind("flashlight on"))
        assertEquals(CommandKind.TORCH_OFF, kind("flashlight off"))
    }

    @Test
    fun volume() {
        assertEquals(CommandKind.VOLUME_UP, kind("volume up"))
        assertEquals(CommandKind.VOLUME_DOWN, kind("volume down"))
        assertEquals(CommandKind.VOLUME_DOWN, kind("quieter"))
    }

    @Test
    fun helpAndGreeting() {
        assertEquals(CommandKind.HELP, kind("what can you do"))
        assertEquals(CommandKind.HELP, kind("help"))
        assertEquals(CommandKind.GREETING, kind("hello"))
    }

    @Test
    fun openAppBeatsNothing() {
        assertEquals(CommandKind.OPEN_APP, kind("open WhatsApp"))
        assertEquals("whatsapp", arg("open WhatsApp"))
    }

    @Test
    fun unknownSentenceGoesToTheModel() {
        assertNull(PhraseMatcher.match("who won the world cup"))
        assertNull(PhraseMatcher.match(""))
    }

    @Test
    fun localCommandsNeedNoKey() {
        // These must all match locally, before any AI call.
        assertEquals(CommandKind.CAMERA, kind("open camera"))
        assertEquals(CommandKind.LOCATION, kind("where am i"))
        assertEquals(CommandKind.TIME, kind("what time is it"))
        assertEquals(CommandKind.DATE, kind("date"))
        assertEquals(CommandKind.DATE, kind("what is the date"))
        assertEquals(CommandKind.DATE, kind("today's date"))
        assertEquals(CommandKind.BATTERY, kind("battery"))
        assertEquals(CommandKind.TORCH_ON, kind("flashlight on"))
        assertEquals(CommandKind.TORCH_OFF, kind("flashlight off"))
        assertEquals(CommandKind.VOLUME_UP, kind("volume up"))
        assertEquals(CommandKind.VOLUME_DOWN, kind("volume down"))
        assertEquals(CommandKind.ALARM, kind("alarm at 7:30"))
        assertEquals("7:30", arg("alarm at 7:30"))
        assertEquals(CommandKind.TIMER, kind("timer 5 minutes"))
        assertEquals("300", arg("timer 5 minutes"))
        assertEquals(CommandKind.FIND_PHONE, kind("find my phone"))
        assertEquals(CommandKind.JOKE, kind("tell me a joke"))
        assertEquals(CommandKind.WEATHER, kind("weather in Delhi"))
        assertEquals("delhi", arg("weather in Delhi"))
        assertEquals(CommandKind.MATH, kind("12 + 8"))
        assertEquals(CommandKind.MATH, kind("15% of 200"))
        assertEquals(CommandKind.MATH, kind("square root of 81"))
    }

    @Test
    fun findMyPhone() {
        assertEquals(CommandKind.FIND_PHONE, kind("Sona, where are you?"))
        assertEquals(CommandKind.FIND_PHONE, kind("where are you"))
        assertEquals(CommandKind.FIND_PHONE, kind("where r u"))
        assertEquals(CommandKind.FIND_PHONE, kind("find my phone"))
        assertEquals(CommandKind.FIND_PHONE, kind("where is my phone"))
        assertNull(PhraseMatcher.match("where are your keys"))
    }
}
