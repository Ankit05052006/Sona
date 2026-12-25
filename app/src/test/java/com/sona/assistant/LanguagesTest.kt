package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagesTest {

    @Test
    fun hasTwentyThreeLanguageChoices() {
        assertEquals(23, Languages.all.size)
        assertEquals(23, Languages.all.map { it.code }.toSet().size)
    }

    @Test
    fun hasAllIndianLanguagesAndEnglish() {
        val codes = Languages.all.map { it.code }.toSet()
        assertTrue("en-US" in codes)
        for (code in listOf(
            "as-IN", "bn-IN", "brx-IN", "doi-IN", "gu-IN", "hi-IN", "kn-IN", "ks-IN",
            "kok-IN", "mai-IN", "ml-IN", "mni-IN", "mr-IN", "ne-IN", "or-IN", "pa-IN",
            "sa-IN", "sat-IN", "sd-IN", "ta-IN", "te-IN", "ur-IN"
        )) {
            assertTrue("missing $code", code in codes)
        }
    }

    @Test
    fun namesAreReadable() {
        assertEquals("Hindi", Languages.nameFor("hi-IN"))
        assertEquals("English", Languages.nameFor("unknown"))
        assertTrue(Languages.labelFor("ta-IN").contains("Tamil"))
    }
}

class AiProvidersTest {

    @Test
    fun hasOneProviderWithHttps() {
        assertEquals(1, AiProviders.all.size)
        assertEquals(1, AiProviders.all.map { it.id }.toSet().size)
        for (p in AiProviders.all) {
            assertTrue(p.baseUrl.startsWith("https://"))
            assertTrue(p.defaultModel.isNotBlank())
        }
    }

    @Test
    fun modelFallsBackToProviderDefault() {
        assertEquals(BuildConfig.ARK_MODEL, AiProviders.modelFor("byteplus", ""))
        assertEquals("my-model", AiProviders.modelFor("byteplus", "my-model"))
        assertEquals("byteplus", AiProviders.byId("missing").id)
        assertEquals("byteplus", AiProviders.byId("gemini").id)
        assertEquals("byteplus", AiProviders.byId("groq").id)
    }

    @Test
    fun oldKeyWithoutSavedProviderStaysOnBytePlus() {
        assertEquals("byteplus", AiProviders.resolveProvider(null, true))
        assertEquals("byteplus", AiProviders.resolveProvider("", true))
        assertEquals("byteplus", AiProviders.resolveProvider(null, false))
        assertEquals("byteplus", AiProviders.resolveProvider("groq", true))
        assertEquals("byteplus", AiProviders.resolveProvider("gemini", true))
    }

    @Test
    fun bytePlusModelComesFromBuildConfig() {
        assertEquals(BuildConfig.ARK_MODEL, AiProviders.byId("byteplus").defaultModel)
    }
}
