package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4: user-defined routines. */
class CustomRoutinesTest {

    @Test
    fun createsRoutineFromWhenISay() {
        val r = CustomRoutines.parseCreate("when I say party mode do silent and flashlight off")
        assertNotNull(r)
        assertEquals("party mode", r!!.name)
        assertEquals(listOf("silent", "flashlight off"), r.steps)
    }

    @Test
    fun createsRoutineWithColonAndThen() {
        val r = CustomRoutines.parseCreate("create routine study time: silent then flashlight off")
        assertEquals("study time", r!!.name)
        assertEquals(listOf("silent", "flashlight off"), r.steps)
    }

    @Test
    fun createsRoutineWithFor() {
        val r = CustomRoutines.parseCreate("new routine movie for silent and volume up")
        assertEquals("movie", r!!.name)
        assertEquals(listOf("silent", "volume up"), r.steps)
    }

    @Test
    fun badRoutineSentencesAreRefused() {
        assertNull(CustomRoutines.parseCreate("good night"))
        assertNull(CustomRoutines.parseCreate("when I say do silent"))
        assertNull(CustomRoutines.parseCreate("create routine : silent"))
    }

    @Test
    fun deleteAndListWords() {
        assertEquals("party mode", CustomRoutines.parseDelete("delete routine party mode"))
        assertEquals("study time", CustomRoutines.parseDelete("remove routine Study Time"))
        assertNull(CustomRoutines.parseDelete("delete reminder 1"))
        assertTrue(CustomRoutines.isList("my routines"))
        assertTrue(CustomRoutines.isList("list routines"))
        assertFalse(CustomRoutines.isList("good night"))
    }

    @Test
    fun findMatchesNameWithOrWithoutVerb() {
        val list = listOf(CustomRoutine("party mode", listOf("silent")))
        assertEquals("party mode", CustomRoutines.find(list, "party mode")!!.name)
        assertEquals("party mode", CustomRoutines.find(list, "run party mode")!!.name)
        assertEquals("party mode", CustomRoutines.find(list, "Start Party Mode.")!!.name)
        assertNull(CustomRoutines.find(list, "good night"))
        assertNull(CustomRoutines.find(list, "run"))
    }

    @Test
    fun addReplacesSameNameAndCapsTheList() {
        val old = (1..CustomRoutines.MAX_ROUTINES).map { CustomRoutine("r$it", listOf("silent")) }
        val added = CustomRoutines.add(old, CustomRoutine("party mode", listOf("silent", "volume up")))
        assertEquals(CustomRoutines.MAX_ROUTINES, added.size)
        assertEquals("party mode", added.last().name)
        val replaced = CustomRoutines.add(added, CustomRoutine("party mode", listOf("flashlight off")))
        assertEquals(1, replaced.count { it.name == "party mode" })
        assertEquals(listOf("flashlight off"), replaced.last().steps)
        val removed = CustomRoutines.remove(replaced, "party mode")
        assertEquals(replaced.size - 1, removed.size)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val list = listOf(
            CustomRoutine("party mode", listOf("silent", "flashlight off")),
            CustomRoutine("study time", listOf("silent", "set an alarm for 7"))
        )
        assertEquals(list, CustomRoutines.decode(CustomRoutines.encode(list)))
        assertEquals(emptyList<CustomRoutine>(), CustomRoutines.decode(""))
        assertEquals(emptyList<CustomRoutine>(), CustomRoutines.decode("bad line without steps"))
    }
}
