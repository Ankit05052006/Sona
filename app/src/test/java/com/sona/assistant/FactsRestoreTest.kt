package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FactsRestoreTest {

    @Test
    fun restoreFactsReplaceOldFacts() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.setFact(c, "brother", "Old Name")

        Prefs.replaceFacts(c, mapOf("sister" to "Mina", "brother" to "Ritam"))

        assertEquals("Mina", Prefs.fact(c, "sister"))
        assertEquals("Ritam", Prefs.fact(c, "brother"))
        assertNull(Prefs.fact(c, "mother"))
        val relations = Prefs.allFacts(c).keys.map { it.removePrefix("fact_") }.toSet()
        assertEquals(setOf("sister", "brother"), relations)
    }

    @Test
    fun restoreEmptyFactsRemovesAllOldFacts() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.setFact(c, "father", "Das")

        Prefs.replaceFacts(c, emptyMap())

        assertNull(Prefs.fact(c, "mother"))
        assertNull(Prefs.fact(c, "father"))
        assertTrue(Prefs.allFacts(c).isEmpty())
    }

    @Test
    fun replaceFactsIgnoresBlankEntries() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.replaceFacts(c, mapOf("sister" to "Mina", " " to "Ghost", "brother" to "  "))
        assertEquals("Mina", Prefs.fact(c, "sister"))
        assertNull(Prefs.fact(c, "mother"))
        assertEquals(1, Prefs.allFacts(c).size)
    }

    @Test
    fun backupRestoreReplacesFactsEndToEnd() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        Prefs.setFact(c, "brother", "Old Name")
        val data = BackupData(
            settings = mapOf("language" to "en-US"),
            facts = mapOf("brother" to "Ritam", "sister" to "Mina")
        )
        val result = Backup.restoreResult(c, BackupCodec.encode(data))
        assertTrue(result.ok)
        assertTrue(result.message.startsWith("Backup restored."))
        assertEquals("Ritam", Prefs.fact(c, "brother"))
        assertEquals("Mina", Prefs.fact(c, "sister"))
        assertNull(Prefs.fact(c, "mother"))
    }

    @Test
    fun badBackupResultIsNotOkAndLeavesFactsAlone() {
        val c = FakeContext()
        Prefs.setFact(c, "mother", "Rina")
        val result = Backup.restoreResult(c, "not a backup")
        assertTrue(!result.ok)
        assertEquals("Rina", Prefs.fact(c, "mother"))
    }
}
