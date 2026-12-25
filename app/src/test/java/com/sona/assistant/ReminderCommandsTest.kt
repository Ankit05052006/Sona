package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderCommandsTest {

    @Test
    fun listPhrases() {
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("reminders"))
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("my reminders"))
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("show my reminders"))
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("list reminders"))
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("what are my reminders?"))
        assertEquals(ReminderCommand.ListAll, ReminderCommands.parse("tell me my reminders"))
    }

    @Test
    fun deleteByNumber() {
        assertEquals(ReminderCommand.Delete(2, null, false), ReminderCommands.parse("delete reminder 2"))
        assertEquals(ReminderCommand.Delete(2, null, false), ReminderCommands.parse("cancel reminder number 2"))
        assertEquals(ReminderCommand.Delete(3, null, false), ReminderCommands.parse("remove reminder #3"))
        assertEquals(ReminderCommand.Delete(1, null, false), ReminderCommands.parse("clear reminder 1"))
    }

    @Test
    fun deleteAll() {
        assertEquals(ReminderCommand.Delete(null, null, true), ReminderCommands.parse("delete all reminders"))
        assertEquals(ReminderCommand.Delete(null, null, true), ReminderCommands.parse("remove all my reminders"))
        assertEquals(ReminderCommand.Delete(null, null, true), ReminderCommands.parse("clear all reminders"))
    }

    @Test
    fun deleteByText() {
        assertEquals(
            ReminderCommand.Delete(null, "call home", false),
            ReminderCommands.parse("delete reminder to call home")
        )
        assertEquals(
            ReminderCommand.Delete(null, "pay rent", false),
            ReminderCommands.parse("delete reminder about pay rent")
        )
    }

    @Test
    fun editTime() {
        assertEquals(ReminderCommand.Edit(2, "8 pm"), ReminderCommands.parse("change reminder 2 to 8 pm"))
        assertEquals(ReminderCommand.Edit(2, "8 pm"), ReminderCommands.parse("change reminder 2 time to 8 pm"))
        assertEquals(ReminderCommand.Edit(2, "8 pm to buy milk"), ReminderCommands.parse("change reminder 2 to 8 pm to buy milk"))
    }

    @Test
    fun editMessage() {
        assertEquals(ReminderCommand.Edit(2, "buy milk"), ReminderCommands.parse("change reminder 2 message to buy milk"))
        assertEquals(ReminderCommand.Edit(1, "call mom"), ReminderCommands.parse("rename reminder 1 to call mom"))
    }

    @Test
    fun editWithoutNumber() {
        assertEquals(ReminderCommand.Edit(null, "8 pm"), ReminderCommands.parse("edit reminder to 8 pm"))
    }

    @Test
    fun normalReminderIsNotAnAction() {
        assertNull(ReminderCommands.parse("remind me at 6 pm to take medicine"))
        assertNull(ReminderCommands.parse("remind me in 20 minutes to drink water"))
        assertNull(ReminderCommands.parse("call mom"))
        assertNull(ReminderCommands.parse("what time is it"))
    }
}
