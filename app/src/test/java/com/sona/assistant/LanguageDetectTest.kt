package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageDetectTest {

    @Test
    fun uniqueScriptsGiveTheirLanguage() {
        assertEquals("hi-IN", LanguageDetect.detect("आज मौसम कैसा है", "en-US"))
        assertEquals("ta-IN", LanguageDetect.detect("இன்று வானிலை எப்படி", "en-US"))
        assertEquals("te-IN", LanguageDetect.detect("ఈరోజు వాతావరణం ఎలా ఉంది", "en-US"))
        assertEquals("kn-IN", LanguageDetect.detect("ಇಂದು ಹವಾಮಾನ ಹೇಗಿದೆ", "en-US"))
        assertEquals("ml-IN", LanguageDetect.detect("ഇന്ന് കാലാവസ്ഥ എങ്ങനെ", "en-US"))
        assertEquals("gu-IN", LanguageDetect.detect("આજે હવામાન કેવું છે", "en-US"))
        assertEquals("pa-IN", LanguageDetect.detect("ਅੱਜ ਮੌਸਮ ਕਿਵੇਂ ਹੈ", "en-US"))
        assertEquals("or-IN", LanguageDetect.detect("ଆଜି ପାଗ କେମିତି", "en-US"))
        assertEquals("ur-IN", LanguageDetect.detect("آج موسم کیسا ہے", "en-US"))
        assertEquals("sat-IN", LanguageDetect.detect("ᱥᱟᱱᱛᱟᱲᱤ", "en-US"))
        assertEquals("mni-IN", LanguageDetect.detect("ꯃꯤꯇꯩ", "en-US"))
    }

    @Test
    fun sharedScriptsUseSettingsWhenItMatches() {
        assertEquals("mr-IN", LanguageDetect.detect("आज मौसम कसा आहे", "mr-IN"))
        assertEquals("hi-IN", LanguageDetect.detect("आज मौसम कैसा है", "en-US"))
        assertEquals("as-IN", LanguageDetect.detect("আজি বতৰ কেনে", "as-IN"))
        assertEquals("bn-IN", LanguageDetect.detect("আজ আবহাওয়া কেমন", "en-US"))
        assertEquals("ur-IN", LanguageDetect.detect("آج موسم کیسا ہے", "ur-IN"))
        assertEquals("sd-IN", LanguageDetect.detect("اڄ موسم ڪيئن آهي", "sd-IN"))
    }

    @Test
    fun latinTextIsEnglish() {
        assertEquals("en-US", LanguageDetect.detect("What is the capital of India?", "hi-IN"))
        assertEquals("en-US", LanguageDetect.detect("2 plus 2", "hi-IN"))
    }

    @Test
    fun unsureCasesReturnNullForEnglishFallback() {
        assertNull(LanguageDetect.detect("", "hi-IN"))
        assertNull(LanguageDetect.detect("12345 + 678", "hi-IN"))
        assertNull(LanguageDetect.detect("你好世界", "hi-IN"))
        // One Devanagari letter and one Latin letter: no clear winner.
        assertNull(LanguageDetect.detect("क a", "hi-IN"))
    }
}
