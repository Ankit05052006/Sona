package com.sona.assistant

import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** Reminders must never be written as plaintext. Old plaintext data must stay readable and move
 *  to encrypted storage when possible. */
class RemindersStorageTest {

    private val ctx = FakeContext()
    private val prefs = ctx.getSharedPreferences("sona_prefs", Context.MODE_PRIVATE)
    private val at = 1900000000000L

    @After
    fun reset() {
        Reminders.store = EncryptedReminderStore
    }

    private fun line(id: Long, atMillis: Long, message: String): String {
        val text = Base64.getEncoder().encodeToString(message.toByteArray(Charsets.UTF_8))
        return "$id\t$atMillis\t$text"
    }

    @Test
    fun oldPlaintextIsMovedToEncryptedStorage() {
        val store = MemoryReminderStore()
        Reminders.store = store
        prefs.edit().putString("reminders_json", line(1L, at, "Call home")).apply()

        val list = Reminders.all(ctx)
        assertEquals(1, list.size)
        assertEquals("Call home", list[0].message)
        assertEquals(line(1L, at, "Call home"), store.data)
        assertFalse(prefs.contains("reminders_json"))
    }

    @Test
    fun oldPlaintextStaysReadableWhenEncryptionFails() {
        val store = MemoryReminderStore(failWrites = true)
        Reminders.store = store
        prefs.edit().putString("reminders_json", line(1L, at, "Call home")).apply()

        val list = Reminders.all(ctx)
        assertEquals(1, list.size)
        assertEquals("Call home", list[0].message)
        assertNull(store.data)
        // The old copy is kept, not deleted, so the user does not lose data.
        assertTrue(prefs.contains("reminders_json"))
    }

    @Test
    fun oldJsonFormatIsReadableAndMigrated() {
        val store = MemoryReminderStore()
        Reminders.store = store
        prefs.edit().putString(
            "reminders_json",
            """[{"id":1,"at":$at,"msg":"Pay rent"}]"""
        ).apply()

        val list = Reminders.all(ctx)
        assertEquals(1, list.size)
        assertEquals("Pay rent", list[0].message)
        assertTrue(store.data!!.contains("Pay rent".let { Base64.getEncoder().encodeToString(it.toByteArray()) }))
        assertFalse(prefs.contains("reminders_json"))
    }

    @Test
    fun newRemindersNeverUsePlaintext() {
        val store = MemoryReminderStore()
        Reminders.store = store
        assertTrue(Reminders.add(ctx, at, "Drink water"))
        assertFalse(prefs.contains("reminders_json"))
        assertNull(prefs.getString("reminders_json", null))
        assertEquals(listOf("Drink water"), Reminders.all(ctx).map { it.message })
    }

    @Test
    fun addFailsCleanlyWhenEncryptedStorageFails() {
        Reminders.store = MemoryReminderStore(failWrites = true)
        assertFalse(Reminders.add(ctx, at, "Drink water"))
        assertTrue(Reminders.all(ctx).isEmpty())
        assertFalse(prefs.contains("reminders_json"))
    }

    @Test
    fun updateAndDeleteUseEncryptedStorageOnly() {
        val store = MemoryReminderStore()
        Reminders.store = store
        assertTrue(Reminders.add(ctx, at, "Call home"))
        val id = Reminders.all(ctx).single().id
        assertTrue(Reminders.update(ctx, id, at + 60000, "Call mom"))
        assertEquals("Call mom", Reminders.all(ctx).single().message)
        assertFalse(prefs.contains("reminders_json"))
        assertTrue(Reminders.delete(ctx, id))
        assertTrue(Reminders.all(ctx).isEmpty())
        assertFalse(prefs.contains("reminders_json"))
    }

    @Test
    fun realEncryptedStoreWritesNoPlaintextWhenKeystoreIsMissing() {
        Reminders.store = EncryptedReminderStore
        // On the computer there is no Android Keystore, so the write must fail and store no plaintext.
        assertFalse(EncryptedReminderStore.write(ctx, line(1L, at, "Call home")))
        assertFalse(prefs.contains("reminders_json"))
        assertNull(EncryptedReminderStore.read(ctx))
    }
}
