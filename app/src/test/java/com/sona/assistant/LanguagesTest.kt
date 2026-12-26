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
    fun hasGeminiAndBytePlusWithHttps() {
        assertEquals(2, AiProviders.all.size)
        assertEquals(2, AiProviders.all.map { it.id }.toSet().size)
        for (p in AiProviders.all) {
            assertTrue(p.baseUrl.startsWith("https://"))
            assertTrue(p.defaultModel.isNotBlank())
        }
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/openai",
            AiProviders.byId("gemini").baseUrl
        )
        assertEquals("gemini-3.8-flash", AiProviders.byId("gemini").defaultModel)
    }

    @Test
    fun modelFallsBackToProviderDefault() {
        assertEquals(BuildConfig.ARK_MODEL, AiProviders.modelFor("byteplus", ""))
        assertEquals("my-model", AiProviders.modelFor("byteplus", "my-model"))
        assertEquals("gemini-3.8-flash", AiProviders.modelFor("gemini", ""))
        assertEquals("gemini-4-hydrogen", AiProviders.modelFor("gemini", "gemini-4-hydrogen"))
        assertEquals("gemini", AiProviders.byId("missing").id)
        assertEquals("gemini", AiProviders.byId("groq").id)
        assertEquals("byteplus", AiProviders.byId("byteplus").id)
    }

    @Test
    fun freshInstallGetsFreeGeminiAndOldKeyStaysOnBytePlus() {
        // Fresh install, no key: the free service is the default.
        assertEquals("gemini", AiProviders.resolveProvider(null, false))
        assertEquals("gemini", AiProviders.resolveProvider("", false))
        // A key saved before the picker existed stays on BytePlus.
        assertEquals("byteplus", AiProviders.resolveProvider(null, true))
        assertEquals("byteplus", AiProviders.resolveProvider("", true))
        // A saved choice is kept.
        assertEquals("gemini", AiProviders.resolveProvider("gemini", true))
        assertEquals("byteplus", AiProviders.resolveProvider("byteplus", false))
        // An old removed id falls back without crashing.
        assertEquals("byteplus", AiProviders.resolveProvider("groq", true))
    }

    @Test
    fun bytePlusModelComesFromBuildConfig() {
        assertEquals(BuildConfig.ARK_MODEL, AiProviders.byId("byteplus").defaultModel)
    }
}
