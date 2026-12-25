package com.sona.assistant

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the real CommandRouter on the computer with an in-memory Context. */
class CommandRouterTest {

    private val ctx = FakeContext()

    @Before
    fun setUp() {
        // No Android Keystore on the computer, so tests use an in-memory store.
        Reminders.store = MemoryReminderStore()
    }

    @After
    fun cleanUp() {
        PendingReminder.clear()
        Reminders.store = EncryptedReminderStore
    }

    @Test
    fun mathRunsLocally() = runBlocking {
        assertEquals("Answer: 4", CommandRouter.handle(ctx, "what is 2 + 2", "en-US"))
    }

    @Test
    fun timeRunsLocally() = runBlocking {
        val reply = CommandRouter.handle(ctx, "what time is it", "en-US")
        assertTrue(reply!!.startsWith("It is "))
    }

    @Test
    fun dateRunsLocally() = runBlocking {
        val reply = CommandRouter.handle(ctx, "what is the date", "en-US")
        assertTrue(reply!!.startsWith("Today is "))
    }

    @Test
    fun greetingGreets() = runBlocking {
        assertEquals("Hello. I am Sona. What can I do?", CommandRouter.handle(ctx, "hello", "en-US"))
    }

    @Test
    fun helpListsThingsSonaCanDo() = runBlocking {
        val reply = CommandRouter.handle(ctx, "what can you do", "en-US")
        assertTrue(reply!!.contains("open apps"))
    }

    @Test
    fun blockWithoutNumberAsks() = runBlocking {
        assertEquals("Tell me which number to block.", CommandRouter.handle(ctx, "block", "en-US"))
    }

    @Test
    fun unknownQuestionGoesToModel() = runBlocking {
        assertNull(CommandRouter.handle(ctx, "xyzzy flurb", "en-US"))
    }

    @Test
    fun reminderWithoutAmPmAsksMorningOrEvening() = runBlocking {
        val reply = CommandRouter.handle(ctx, "remind me at 7 to take medicine", "en-US")
        assertTrue(reply!!.contains("morning or"))
        assertTrue(reply.contains("evening"))
        val done = CommandRouter.handle(ctx, "evening", "en-US")
        assertTrue(done!!.startsWith("Reminder set for 7:00 PM"))
        assertTrue(done.contains("Take medicine"))
        // The reply is saved in the reminder list.
        assertTrue(Reminders.all(ctx).any { it.message == "Take medicine" })
    }

    @Test
    fun ambiguousReminderCanBeCancelled() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 to take medicine", "en-US")
        assertEquals("Cancelled.", CommandRouter.handle(ctx, "cancel", "en-US"))
    }

    @Test
    fun relativeReminderReadsBack() = runBlocking {
        val reply = CommandRouter.handle(ctx, "remind me in 20 minutes to drink water", "en-US")
        assertTrue(reply!!.startsWith("Reminder set for "))
        assertTrue(reply.contains("Drink water"))
    }

    @Test
    fun reminderWithoutTimeAsksWhen() = runBlocking {
        val reply = CommandRouter.handle(ctx, "remind me to call home", "en-US")
        assertTrue(reply!!.startsWith("When should I remind you"))
    }

    @Test
    fun spokenListShowsNumbersAndText() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        val reply = CommandRouter.handle(ctx, "my reminders", "en-US")
        assertTrue(reply!!.startsWith("You have 1 reminder."))
        assertTrue(reply.contains("1. "))
        assertTrue(reply.contains("Call home"))
    }

    @Test
    fun emptyListSaysNone() = runBlocking {
        assertEquals("You have no reminders.", CommandRouter.handle(ctx, "show reminders", "en-US"))
    }

    @Test
    fun spokenDeleteAsksThenDeletes() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        val ask = CommandRouter.handle(ctx, "delete reminder 1", "en-US")
        assertTrue(ask!!.startsWith("Delete reminder: "))
        assertTrue(ask.contains("Call home"))
        assertTrue(ask.endsWith("Say yes or cancel."))
        val done = CommandRouter.handle(ctx, "yes", "en-US")
        assertEquals("Deleted reminder: Call home.", done)
        assertTrue(Reminders.all(ctx).isEmpty())
    }

    @Test
    fun spokenDeleteCanBeCancelled() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        CommandRouter.handle(ctx, "delete reminder 1", "en-US")
        assertEquals("Kept it.", CommandRouter.handle(ctx, "no", "en-US"))
        assertEquals(1, Reminders.all(ctx).size)
    }

    @Test
    fun spokenDeleteByText() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        CommandRouter.handle(ctx, "remind me at 8 pm to pay rent", "en-US")
        val ask = CommandRouter.handle(ctx, "delete reminder to pay rent", "en-US")
        assertTrue(ask!!.startsWith("Delete reminder: "))
        assertTrue(ask.contains("Pay rent"))
        CommandRouter.handle(ctx, "yes", "en-US")
        assertEquals(listOf("Call home"), Reminders.all(ctx).map { it.message })
    }

    @Test
    fun spokenDeleteAll() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        CommandRouter.handle(ctx, "remind me at 8 pm to pay rent", "en-US")
        assertEquals("Delete all 2 reminders? Say yes or cancel.", CommandRouter.handle(ctx, "delete all reminders", "en-US"))
        assertEquals("Deleted all reminders.", CommandRouter.handle(ctx, "yes", "en-US"))
        assertTrue(Reminders.all(ctx).isEmpty())
    }

    @Test
    fun spokenEditTime() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        val reply = CommandRouter.handle(ctx, "change reminder 1 to 8 pm", "en-US")
        assertTrue(reply!!.startsWith("Updated. Reminder set for 8:00 PM"))
        assertTrue(reply.contains("Call home"))
        val r = Reminders.all(ctx).single()
        assertEquals("Call home", r.message)
        val hour = java.time.Instant.ofEpochMilli(r.atMillis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().hour
        assertEquals(20, hour)
    }

    @Test
    fun spokenEditMessage() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        assertEquals(
            "Updated reminder 1: Buy milk.",
            CommandRouter.handle(ctx, "change reminder 1 message to buy milk", "en-US")
        )
        assertEquals("Buy milk", Reminders.all(ctx).single().message)
        assertEquals(
            "Updated reminder 1: Call mom.",
            CommandRouter.handle(ctx, "rename reminder 1 to call mom", "en-US")
        )
    }

    @Test
    fun spokenEditAmbiguousTimeAsks() = runBlocking {
        CommandRouter.handle(ctx, "remind me at 7 pm to call home", "en-US")
        val ask = CommandRouter.handle(ctx, "change reminder 1 to 5", "en-US")
        assertTrue(ask!!.contains("morning or"))
        val done = CommandRouter.handle(ctx, "evening", "en-US")
        assertTrue(done!!.startsWith("Updated. Reminder set for 5:00 PM"))
        assertTrue(Reminders.all(ctx).single().message == "Call home")
    }
}
