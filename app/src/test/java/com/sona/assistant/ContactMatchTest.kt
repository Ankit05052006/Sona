package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatchTest {

    private val contacts = listOf(
        ContactEntry("Pritham", "+919000000001"),
        ContactEntry("Ritam", "+919000000002"),
        ContactEntry("Ritam Das", "+919000000003"),
        ContactEntry("Ankit Kumar", "+919000000004"),
        ContactEntry("Ankit", "+919000000005")
    )

    @Test
    fun exactNameWinsWhenNoOtherContactFits() {
        val two = listOf(
            ContactEntry("Pritham", "+919000000001"),
            ContactEntry("Ritam", "+919000000002")
        )
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("Ritam", two))
    }

    @Test
    fun similarNameIsNeverPickedAutomatically() {
        val onlyPritham = listOf(ContactEntry("Pritham", "+919000000001"))
        val pick = ContactMatch.pick("Ritam", onlyPritham)
        assertTrue(pick is ContactPick.Options)
        assertTrue((pick as ContactPick.Options).fuzzy)
    }

    @Test
    fun misheardNameOffersTheCloseMatch() {
        val only = listOf(ContactEntry("Shournodip", "+919000000010"))
        val pick = ContactMatch.pick("Sonnodip", only)
        assertTrue(pick is ContactPick.Options)
        val options = (pick as ContactPick.Options).options
        assertEquals(1, options.size)
        assertEquals("Shournodip", options[0].name)
        assertTrue(pick.fuzzy)
    }

    @Test
    fun bibaAndGfBibaAreOfferedAsChoices() {
        val list = listOf(
            ContactEntry("Biba", "+919000000020"),
            ContactEntry("GF Biba", "+919000000021")
        )
        val pick = ContactMatch.pick("Biba", list)
        assertTrue(pick is ContactPick.Options)
        val options = (pick as ContactPick.Options).options
        assertEquals(listOf("Biba", "GF Biba"), options.map { it.name })
        assertFalse((pick as ContactPick.Options).fuzzy)
    }

    @Test
    fun sonnodipMatchesWarnadip() {
        val only = listOf(ContactEntry("Warnadip", "+919000000030"))
        val pick = ContactMatch.pick("Sonnodip", only)
        assertTrue(pick is ContactPick.Options)
        val found = pick as ContactPick.Options
        assertTrue(found.fuzzy)
        assertEquals(listOf("Warnadip"), found.options.map { it.name })
    }

    @Test
    fun twoRitamsAskBeforeCalling() {
        val pick = ContactMatch.pick("ritam", contacts)
        assertTrue(pick is ContactPick.Options)
        val names = (pick as ContactPick.Options).options.map { it.name }
        assertTrue(names.contains("Ritam"))
        assertTrue(names.contains("Ritam Das"))
    }

    @Test
    fun numberQueryIsNotMatchedByName() {
        assertEquals(ContactPick.None, ContactMatch.pick("9876543210", contacts))
    }

    @Test
    fun sameNameWithTwoNumbersAsksFirst() {
        val two = listOf(
            ContactEntry("Ritam", "+919000000002"),
            ContactEntry("Ritam", "+919000000009")
        )
        val pick = ContactMatch.pick("Ritam", two)
        assertTrue(pick is ContactPick.Options)
        val options = (pick as ContactPick.Options).options
        assertEquals(2, options.size)
        assertFalse(pick.fuzzy)
    }

    @Test
    fun duplicateSameNameAndNumberIsOneContact() {
        val two = listOf(
            ContactEntry("Ritam", "+919000000002"),
            ContactEntry("Ritam", "+919000000002")
        )
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("Ritam", two))
    }

    @Test
    fun prefixAndSubstringNeverAutoDial() {
        val prefixOnly = listOf(ContactEntry("Ritambhara", "+919000000040"))
        assertTrue(ContactMatch.pick("Ritam", prefixOnly) is ContactPick.Options)
        val substringOnly = listOf(ContactEntry("Haritam", "+919000000041"))
        assertTrue(ContactMatch.pick("Ritam", substringOnly) is ContactPick.Options)
        val exactAndPrefix = listOf(
            ContactEntry("Ritam", "+919000000002"),
            ContactEntry("Ritambhara", "+919000000040")
        )
        assertTrue(ContactMatch.pick("Ritam", exactAndPrefix) is ContactPick.Options)
    }
}

class CallChoiceTest {

    @Test
    fun readsFirstSecondAndNumbers() {
        assertEquals(0, CallChoice.parse("first", 2))
        assertEquals(1, CallChoice.parse("Second option", 2))
        assertEquals(0, CallChoice.parse("1", 2))
        assertEquals(1, CallChoice.parse("2.", 2))
        assertEquals(0, CallChoice.parse("पहला", 2))
        assertEquals(1, CallChoice.parse("doosra", 2))
        assertEquals(null, CallChoice.parse("third", 2))
        assertEquals(null, CallChoice.parse("what is the time", 2))
    }

    @Test
    fun readsCancel() {
        assertTrue(CallChoice.isCancel("cancel"))
        assertTrue(CallChoice.isCancel("No"))
        assertTrue(CallChoice.isCancel("never mind"))
        assertFalse(CallChoice.isCancel("first"))
    }

    @Test
    fun yesAcceptsOneSuggestionAndNameChoosesOption() {
        val ritam = ContactOption("Ritam", "+919000000002")
        val das = ContactOption("Ritam Das", "+919000000003")
        assertEquals(CallDecision.Dial(ritam), CallChoice.decide("yes", listOf(ritam)))
        assertEquals(CallDecision.Dial(ritam), CallChoice.decide("haan", listOf(ritam)))
        val both = listOf(ritam, das)
        assertEquals(CallDecision.Dial(das), CallChoice.decide("Ritam Das", both))
        assertEquals(CallDecision.Dial(ritam), CallChoice.decide("ritam", both))
        assertEquals(null, CallChoice.decide("yes", both))
    }

    @Test
    fun firstAndSecondDialTheRightOption() {
        val biba = ContactOption("Biba", "+919000000020")
        val gf = ContactOption("GF Biba", "+919000000021")
        val options = listOf(biba, gf)
        assertEquals(CallDecision.Dial(biba), CallChoice.decide("first", options))
        assertEquals(CallDecision.Dial(gf), CallChoice.decide("second", options))
        assertEquals(CallDecision.Dial(biba), CallChoice.decide("1", options))
        assertEquals(CallDecision.Dial(gf), CallChoice.decide("2", options))
        assertEquals(CallDecision.Cancel, CallChoice.decide("cancel", options))
        assertEquals(null, CallChoice.decide("what is the time", options))
    }
}
