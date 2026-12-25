package com.sona.assistant

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Local-only mode blocks notification reads and replies before any question or read. */
class NotifyLocalOnlyTest {

    private val ctx = FakeContext()

    private fun localOnly(on: Boolean) {
        Prefs.setLocalOnly(ctx, on)
    }

    @After
    fun cleanUp() {
        Prefs.setLocalOnly(ctx, false)
        PendingConfirm.clear()
        PendingCall.clear()
    }

    @Test
    fun storeBlocksReadsInLocalOnly() {
        localOnly(true)
        assertEquals(NotifyRules.LOCAL_ONLY_READ, NotifyStore.readSummary(ctx))
    }

    @Test
    fun storeBlocksRepliesInLocalOnly() {
        localOnly(true)
        assertEquals(NotifyRules.LOCAL_ONLY_REPLY, NotifyStore.reply(ctx, "Mum", "I am late"))
    }

    @Test
    fun routerBlocksNotificationReadInLocalOnly() = runBlocking {
        localOnly(true)
        assertEquals(
            NotifyRules.LOCAL_ONLY_READ,
            CommandRouter.handle(ctx, "read my notifications", "en-US")
        )
    }

    @Test
    fun routerBlocksNotificationReplyWithoutAsking() = runBlocking {
        localOnly(true)
        val reply = CommandRouter.handle(ctx, "reply to Mum saying I am late", "en-US")
        assertEquals(NotifyRules.LOCAL_ONLY_REPLY, reply)
        assertNull(PendingConfirm.get())
    }

    @Test
    fun modelToolsAreBlockedBeforeAnyQuestion() = runBlocking {
        localOnly(true)
        val read = Agent.runCalls(
            ctx,
            listOf(ToolCall("read_notifications", emptyMap())),
            "en-US"
        )
        assertEquals(NotifyRules.LOCAL_ONLY_READ, read)
        val reply = Agent.runCalls(
            ctx,
            listOf(ToolCall("reply_notification", mapOf("contact" to "Mum", "message" to "hi"))),
            "en-US"
        )
        assertEquals(NotifyRules.LOCAL_ONLY_REPLY, reply)
        assertNull(PendingConfirm.get())
    }

    @Test
    fun localOnlyOffFallsBackToNormalAccessChecks() = runBlocking {
        localOnly(false)
        assertEquals(NotifyStore.NEED_ACCESS, NotifyStore.readSummary(ctx))
        assertEquals(
            NotifyStore.NEED_ACCESS,
            CommandRouter.handle(ctx, "reply to Mum saying I am late", "en-US")
        )
        assertNull(PendingConfirm.get())
    }
}
