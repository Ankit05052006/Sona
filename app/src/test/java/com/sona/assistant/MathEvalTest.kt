package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEvalTest {

    private fun ok(raw: String): String = (MathEval.solve(raw) as MathAnswer.Ok).value

    @Test
    fun addsAndMultiplies() {
        assertEquals("4", ok("2+2"))
        assertEquals("84", ok("what is 12 times 7"))
        assertEquals("15", ok("5 plus 10"))
    }

    @Test
    fun handlesPercentAndRoot() {
        assertEquals("100", ok("20% of 500"))
        assertEquals("30", ok("what is 15 percent of 200"))
        assertEquals("12", ok("square root of 144"))
    }

    @Test
    fun handlesBracketsAndPowers() {
        assertEquals("5", ok("(10+5)/3"))
        assertEquals("1024", ok("2^10"))
        assertEquals("-3", ok("-5+2"))
    }

    @Test
    fun divideByZeroIsSafe() {
        assertEquals(MathAnswer.DivideByZero, MathEval.solve("10/0"))
        assertEquals(MathAnswer.Bad, MathEval.solve("hello"))
    }

    @Test
    fun onlyRealSumsAreMath() {
        assertTrue(MathEval.isMath("what is 2 plus 2"))
        assertTrue(MathEval.isMath("7 * 8"))
        assertFalse(MathEval.isMath("what is 5"))
        assertFalse(MathEval.isMath("weather in Delhi"))
    }
}

class ExtraCommandsTest {

    private fun match(raw: String): Command? = PhraseMatcher.match(raw)

    @Test
    fun weatherFindsCity() {
        assertEquals(CommandKind.WEATHER, match("what is the weather in Delhi today")?.kind)
        assertEquals("delhi", match("what is the weather in Delhi today")?.arg)
        assertEquals("mumbai", match("weather in Mumbai")?.arg)
        assertEquals("", match("what is the weather")?.arg)
        assertEquals("delhi", match("Delhi weather")?.arg)
    }

    @Test
    fun jokeIsACommand() {
        assertEquals(CommandKind.JOKE, match("tell me a joke")?.kind)
        assertEquals(CommandKind.JOKE, match("crack a joke")?.kind)
        assertEquals(CommandKind.JOKE, match("make me laugh")?.kind)
    }

    @Test
    fun mathsIsACommand() {
        assertEquals(CommandKind.MATH, match("what is 2 plus 2")?.kind)
        assertEquals(CommandKind.MATH, match("15% of 200")?.kind)
        assertEquals(CommandKind.MATH, match("square root of 144")?.kind)
    }

    @Test
    fun oldCommandsStillWin() {
        assertEquals(CommandKind.ALARM, match("set an alarm for 7")?.kind)
        assertEquals(CommandKind.TIMER, match("timer 5 minutes")?.kind)
        assertEquals(CommandKind.BLOCK, match("block 9876")?.kind)
    }
}
