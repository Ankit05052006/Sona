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
        assertEquals(listOf("Pritham"), (pick as ContactPick.Options).options.map { it.name })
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
    fun exactNameWinsOverFirstNameMatch() {
        val list = listOf(
            ContactEntry("Biba", "+919000000020"),
            ContactEntry("GF Biba", "+919000000021")
        )
        // Exact name "Biba" dials Biba, not GF Biba.
        assertEquals(ContactPick.One("Biba", "+919000000020"), ContactMatch.pick("Biba", list))
        assertEquals(ContactPick.One("GF Biba", "+919000000021"), ContactMatch.pick("GF Biba", list))
        // A first name shared by two contacts still asks.
        val two = listOf(
            ContactEntry("Ankit Kumar", "+919000000004"),
            ContactEntry("Ankit Mondal", "+919000000005")
        )
        assertTrue(ContactMatch.pick("Ankit", two) is ContactPick.Options)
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
    fun exactNameWinsWhenAnotherContactSharesTheFirstName() {
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("ritam", contacts))
        assertEquals(ContactPick.One("Ritam Das", "+919000000003"), ContactMatch.pick("ritam das", contacts))
        // The first name only, when two contacts start with it, asks which one.
        val two = listOf(
            ContactEntry("Ritam Das", "+919000000003"),
            ContactEntry("Ritam Sen", "+919000000009")
        )
        val pick = ContactMatch.pick("Ritam", two)
        assertTrue(pick is ContactPick.Options)
        assertEquals(listOf("Ritam Das", "Ritam Sen"), (pick as ContactPick.Options).options.map { it.name })
    }

    @Test
    fun spokenSpellingsMatchExactNameDirectly() {
        val ritam = listOf(ContactEntry("Ritam", "+919000000002"))
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("Reetam", ritam))
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("Ritham", ritam))
        val ankit = listOf(ContactEntry("Ankit", "+919000000005"))
        assertEquals(ContactPick.One("Ankit", "+919000000005"), ContactMatch.pick("Ankeet", ankit))
        val shreya = listOf(ContactEntry("Shreya", "+919000000006"))
        assertEquals(ContactPick.One("Shreya", "+919000000006"), ContactMatch.pick("Sreya", shreya))
    }

    @Test
    fun twoSpellingsOfTheSameSoundStillAsk() {
        val list = listOf(
            ContactEntry("Ankit", "+919000000004"),
            ContactEntry("Ankeet", "+919000000005")
        )
        val pick = ContactMatch.pick("Ankit", list)
        assertTrue(pick is ContactPick.Options)
        assertEquals(2, (pick as ContactPick.Options).options.size)
    }

    @Test
    fun oneCloseSoundMatchDialsAtOnceButTwoStayChoices() {
        val one = listOf(ContactEntry("Sounodip", "+919000000050"))
        assertEquals(ContactPick.One("Sounodip", "+919000000050"), ContactMatch.pick("Sonnodip", one))
        val two = listOf(
            ContactEntry("Sounodip", "+919000000050"),
            ContactEntry("Sonnadip", "+919000000051")
        )
        val pick = ContactMatch.pick("Sonnodip", two)
        assertTrue(pick is ContactPick.Options)
        assertTrue((pick as ContactPick.Options).fuzzy)
    }

    @Test
    fun accentedAndNonLatinNamesAreNormalized() {
        assertEquals("jose", ContactMatch.norm("José"))
        val list = listOf(ContactEntry("José", "+919000000070"))
        assertEquals(ContactPick.One("José", "+919000000070"), ContactMatch.pick("jose", list))
        val hindi = listOf(ContactEntry("रितम", "+919000000071"))
        assertEquals(ContactPick.One("रितम", "+919000000071"), ContactMatch.pick("रितम", hindi))
    }

    @Test
    fun commonIndianSpellingVariantsMatchDirectly() {
        val pairs = listOf(
            "Reetam" to "Ritam",
            "Ritham" to "Ritam",
            "Ankeet" to "Ankit",
            "Sreya" to "Shreya",
            "Puja" to "Pooja",
            "Aarav" to "Arav",
            "Gourav" to "Gaurav",
            "Dipak" to "Deepak",
            "Nikil" to "Nikhil",
            "Sidharth" to "Siddharth",
            "Sumeet" to "Sumit",
            "Krisna" to "Krishna",
            "Rohith" to "Rohit",
            "Mina" to "Meena"
        )
        for ((spoken, saved) in pairs) {
            val list = listOf(ContactEntry(saved, "+919000000080"))
            val pick = ContactMatch.pick(spoken, list)
            assertEquals("$spoken should match $saved", ContactPick.One(saved, "+919000000080"), pick)
        }
    }

    @Test
    fun shortNamesWithDifferentVowelsStayChoices() {
        val pairs = listOf(
            "Kiran" to "Karan",
            "Rohit" to "Rahat",
            "Suman" to "Saman",
            "Farhan" to "Parhan"
        )
        for ((spoken, saved) in pairs) {
            val list = listOf(ContactEntry(saved, "+919000000081"))
            val pick = ContactMatch.pick(spoken, list)
            assertTrue("$spoken must not dial $saved directly", pick is ContactPick.Options)
            val options = (pick as ContactPick.Options).options
            assertEquals(listOf(saved), options.map { it.name })
        }
    }

    @Test
    fun twoSpellingsOfTheSameSoundStillShowChoices() {
        val list = listOf(
            ContactEntry("Pooja", "+919000000082"),
            ContactEntry("Puja", "+919000000083")
        )
        val pick = ContactMatch.pick("Pooja", list)
        assertTrue(pick is ContactPick.Options)
        assertEquals(2, (pick as ContactPick.Options).options.size)
        val list2 = listOf(
            ContactEntry("Shreya", "+919000000084"),
            ContactEntry("Sreya", "+919000000085")
        )
        assertTrue(ContactMatch.pick("Sreya", list2) is ContactPick.Options)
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
        // An exact name still wins over a different name that starts with it.
        val exactAndPrefix = listOf(
            ContactEntry("Ritam", "+919000000002"),
            ContactEntry("Ritambhara", "+919000000040")
        )
        assertEquals(ContactPick.One("Ritam", "+919000000002"), ContactMatch.pick("Ritam", exactAndPrefix))
        assertFalse(ContactMatch.pick("Ritam", prefixOnly) is ContactPick.One)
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
    fun spokenVariantNamePicksTheOption() {
        val ritam = ContactOption("Ritam", "+919000000002")
        val ritamDas = ContactOption("Ritam Das", "+919000000003")
        assertEquals(CallDecision.Dial(ritam), CallChoice.decide("Reetam", listOf(ritam, ritamDas)))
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
