package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSkillsTest {

    @Test
    fun parsesWhenISayOpenLink() {
        val skill = CustomSkills.parse("when I say morning news open https://news.example.com")
        assertNotNull(skill)
        assertEquals("morning news", skill!!.phrase)
        assertEquals("https://news.example.com", skill.target)
        assertTrue(CustomSkills.isUrl(skill.target))
        assertFalse(CustomSkills.isUrl("YouTube"))
    }

    @Test
    fun parsesOpenAppSkill() {
        val skill = CustomSkills.parse("When I say gym playlist open Spotify")
        assertNotNull(skill)
        assertEquals("Spotify", skill!!.target)
        assertFalse(CustomSkills.isUrl(skill.target))
        assertNull(CustomSkills.parse("what time is it"))
    }

    @Test
    fun addFindAndRemoveSkills() {
        val one = CustomSkills.parse("when I say morning news open https://news.example.com")!!
        val two = CustomSkills.parse("when i say my mail open Gmail")!!
        var list = CustomSkills.add(emptyList(), one)
        list = CustomSkills.add(list, two)
        assertEquals(2, list.size)
        assertEquals("Gmail", CustomSkills.find(list, "my mail")?.target)
        assertEquals("https://news.example.com", CustomSkills.find(list, "Morning News!")?.target)
        assertNull(CustomSkills.find(list, "something else"))
        val left = CustomSkills.remove(list, "morning news")
        assertEquals(1, left.size)
    }

    @Test
    fun encodeAndDecodeRoundTrip() {
        val list = listOf(
            CustomSkill("morning news", "https://news.example.com"),
            CustomSkill("my mail", "Gmail")
        )
        assertEquals(list, CustomSkills.decode(CustomSkills.encode(list)))
    }

    @Test
    fun listAndDeleteCommandsAreRecognized() {
        assertTrue(CustomSkills.isList("my skills"))
        assertTrue(CustomSkills.isList("list skills"))
        assertEquals("morning news", CustomSkills.parseDelete("delete skill morning news"))
        assertNull(CustomSkills.parseDelete("delete routine morning news"))
    }

    @Test
    fun playAgainRecognizesRepeatPhrases() {
        assertTrue(PlayAgainRules.isRepeat("play it again"))
        assertTrue(PlayAgainRules.isRepeat("play that again"))
        assertTrue(PlayAgainRules.isRepeat("repeat that"))
        assertTrue(PlayAgainRules.isRepeat("repeat it."))
        assertFalse(PlayAgainRules.isRepeat("play music"))
        assertFalse(PlayAgainRules.isRepeat("what time is it"))
    }
}
