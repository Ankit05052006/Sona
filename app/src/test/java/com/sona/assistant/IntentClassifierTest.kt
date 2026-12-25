package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

/** These run on the computer, with no phone and no Android.
 * Tests the IntentClassifier as a standalone pure-Kotlin question-type classifier.
 * In the app, PhraseMatcher runs first; this classifier is the fallback for phrases
 * that no command rule matches.
 */
class IntentClassifierTest {

    @Test
    fun smallTalkHowAreYou() {
        // "how are you" is not a PhraseMatcher command, falls to classifier
        assertEquals(QuestionType.SMALL_TALK, IntentClassifier.classify("how are you"))
    }

    @Test
    fun definitionWhatIs() {
        // "what is" is not a PhraseMatcher command in this context
        assertEquals(QuestionType.DEFINITION, IntentClassifier.classify("what is a black hole"))
    }

    @Test
    fun factWhoIs() {
        assertEquals(QuestionType.FACT, IntentClassifier.classify("who is the prime minister"))
    }

    @Test
    fun unknownRandom() {
        assertEquals(QuestionType.UNKNOWN, IntentClassifier.classify("xyzzy flurb"))
    }

    @Test
    fun hindiDefinition() {
        assertEquals(QuestionType.DEFINITION, IntentClassifier.classify("दिल्ली की राजधानी क्या है"))
    }

    @Test
    fun hindiFact() {
        assertEquals(QuestionType.FACT, IntentClassifier.classify("भारत के प्रधानमंत्री कौन हैं"))
    }

    @Test
    fun bengaliNews() {
        assertEquals(QuestionType.CURRENT_EVENT, IntentClassifier.classify("আজকের খবর"))
    }

    @Test
    fun bengaliFact() {
        assertEquals(QuestionType.FACT, IntentClassifier.classify("ভারতের রাজধানী কোথায়"))
    }

    @Test
    fun mixedHindiHowTo() {
        assertEquals(QuestionType.HOW_TO, IntentClassifier.classify("rice कैसे करें"))
    }

    @Test
    fun mixedHindiNews() {
        assertEquals(QuestionType.CURRENT_EVENT, IntentClassifier.classify("delhi की खबर"))
    }

    @Test
    fun mixedBengaliThanks() {
        assertEquals(QuestionType.SMALL_TALK, IntentClassifier.classify("thanks ধন্যবাদ"))
    }
}
